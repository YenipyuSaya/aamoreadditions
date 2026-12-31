package com.aamoreadditions.chainsaw;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.stream.Collectors;
import java.util.List;
import java.util.WeakHashMap;

/** Server-side whole-tree harvest. Ordinary per-block harvesting is retained
 * (loot, enchantments, energy and the NeoForge break/claim events). */
@EventBusSubscriber(modid="aamoreadditions")
public final class ChainsawTreeFelling {
    private record Log(BlockPos pos,Block expected){}
    private record Pending(ServerLevel level,ItemStack stack,BlockPos origin,Block trunk,List<Log> logs,int cost,boolean entireTree){}
    private static final WeakHashMap<ServerPlayer,Pending> PENDING=new WeakHashMap<>();
    private static final ThreadLocal<Boolean> FELLING=ThreadLocal.withInitial(()->false);
    private ChainsawTreeFelling(){}

    // Called from mineBlock after the ordinary break event permits the first cut.
    // NeoForge still has the original block at that point; wait until it is gone.
    public static void consider(ChainsawItem saw,ItemStack stack,ServerLevel level,BlockState state,
                                BlockPos origin,ServerPlayer player) {
        if(FELLING.get()||player.isShiftKeyDown()||player.isCreative()||!saw.powered(stack)
                ||player.getMainHandItem()!=stack)return;
        if(PENDING.containsKey(player))return;
        var tree=findTree(level,state,origin);
        int cost=saw.miningCost(stack);
        if(!tree.isEmpty()){
            // A recognized tree is always prioritized; never cut part of it solely because FE is short.
            if(saw.getEnergyStored(stack)<(long)tree.size()*cost)return;
            var logs=new ArrayList<Log>();
            var family=family(state);
            for(var p:tree){
                if(p.equals(origin))continue;
                BlockState candidate=level.getBlockState(p);
                if(!naturalLog(candidate)||!TreeWoodFamily.matches(family,family(candidate))
                        ||!permitted(level,player,p,candidate.getBlock())||!saw.isCorrectToolForDrops(stack,candidate))return;
                logs.add(new Log(p,candidate.getBlock()));
            }
            if(!logs.isEmpty())PENDING.put(player,new Pending(level,stack,origin.immutable(),state.getBlock(),List.copyOf(logs),cost,true));
            return;
        }
        var ray=player.pick(player.blockInteractionRange(),1,false);
        if(!(ray instanceof BlockHitResult hit)||!hit.getBlockPos().equals(origin))return;
        var positions=areaCandidates(saw,stack,level,state,origin,hit.getDirection(),
                p->permitted(level,player,p,level.getBlockState(p).getBlock()));
        var logs=positions.stream().map(p->new Log(p,level.getBlockState(p).getBlock())).toList();
        if(!logs.isEmpty())PENDING.put(player,new Pending(level,stack,origin.immutable(),state.getBlock(),logs,cost,false));
    }
    public static List<BlockPos> findTree(Level level,BlockState state,BlockPos origin){
        if(!naturalLog(state))return List.of();
        var family=family(state);
        var matches=new HashMap<Block,Boolean>();
        matches.put(state.getBlock(),true);
        return TreeDetector.detect(point(origin),q->{
            var pos=pos(q);
            if(level.isOutsideBuildHeight(pos))return TreeDetector.Cell.OTHER;
            if(!level.hasChunkAt(pos))return TreeDetector.Cell.UNLOADED;
            BlockState b=level.getBlockState(pos);
            // Origin is supplied by mineBlock even where it has already been removed.
            if(pos.equals(origin)||(naturalLog(b)&&matches.computeIfAbsent(b.getBlock(),
                    k->TreeWoodFamily.matches(family,family(b)))))return TreeDetector.Cell.TRUNK;
            if(b.is(BlockTags.LEAVES)&&b.hasProperty(LeavesBlock.PERSISTENT)
                    &&b.hasProperty(LeavesBlock.DISTANCE)&&!b.getValue(LeavesBlock.PERSISTENT)
                    &&b.getValue(LeavesBlock.DISTANCE)<LeavesBlock.DECAY_DISTANCE)return TreeDetector.Cell.NATURAL_LEAF;
            if(b.is(BlockTags.DIRT)||b.is(Blocks.MANGROVE_ROOTS))return TreeDetector.Cell.ROOT_SUPPORT;
            return TreeDetector.Cell.OTHER;
        }).stream().map(ChainsawTreeFelling::pos).toList();
    }
    /** Shared area candidate calculation, client preview and server permissions. */
    public static List<BlockPos> areaCandidates(ChainsawItem saw,ItemStack stack,Level level,BlockState state,
                                               BlockPos origin,Direction face,Predicate<BlockPos> permission){
        int radius=ChainsawUpgrades.profile(stack).radius();
        float hardness=state.getDestroySpeed(level,origin);
        if(radius<=0||hardness<.2f||!state.is(BlockTags.MINEABLE_WITH_AXE)||!saw.powered(stack))return List.of();
        int cost=saw.miningCost(stack);
        int remaining=saw.getEnergyStored(stack)/cost-1;
        var positions=new ArrayList<BlockPos>();
        for(var p:ChainsawUpgrades.areaPositions(origin,face,radius)){
            if(remaining<=0)break;
            if(level.isOutsideBuildHeight(p)||!level.hasChunkAt(p))continue;
            BlockState b=level.getBlockState(p);
            float h=b.getDestroySpeed(level,p);
            if(b.isAir()||!b.is(BlockTags.MINEABLE_WITH_AXE)||b.hasBlockEntity()||h<0||h>hardness+5
                    ||!level.getWorldBorder().isWithinBounds(p)||!permission.test(p)||!saw.isCorrectToolForDrops(stack,b))continue;
            positions.add(p);remaining--;
        }
        return List.copyOf(positions);
    }
    private static TreeWoodFamily.Wood family(BlockState state){
        return new TreeWoodFamily.Wood(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(),
                state.getTags().map(t->t.location().toString()).collect(Collectors.toUnmodifiableSet()));
    }
    private static boolean naturalLog(BlockState state){
        return state.is(BlockTags.LOGS)&&!state.is(Tags.Blocks.STRIPPED_LOGS)
                &&!state.is(Tags.Blocks.STRIPPED_WOODS)&&!state.hasBlockEntity();
    }
    private static boolean permitted(ServerLevel level,ServerPlayer player,BlockPos pos,Block trunk){
        return level.hasChunkAt(pos)&&level.getWorldBorder().isWithinBounds(pos)&&level.mayInteract(player,pos)
                &&level.getBlockState(pos).is(trunk)&&!level.getBlockState(pos).hasBlockEntity()
                &&level.getBlockState(pos).getDestroySpeed(level,pos)>=0;
    }
    @SubscribeEvent public static void onLevelTick(LevelTickEvent.Post event) {
        if(!(event.getLevel() instanceof ServerLevel level))return;
        var ready=new ArrayList<java.util.Map.Entry<ServerPlayer,Pending>>();
        var it=PENDING.entrySet().iterator();
        while(it.hasNext()){
            var e=it.next();
            if(e.getValue().level()!=level)continue;
            if(e.getKey()!=null)ready.add(java.util.Map.entry(e.getKey(),e.getValue()));
            it.remove();
        }
        for(var e:ready)harvest(e.getKey(),e.getValue());
    }
    private static void harvest(ServerPlayer player,Pending p){
        var level=p.level();
        if(player.isRemoved()||!player.isAlive()||player.level()!=level||player.isShiftKeyDown()
                ||player.isCreative()||player.getMainHandItem()!=p.stack()
                ||!(p.stack().getItem() instanceof ChainsawItem saw)
                ||!level.hasChunkAt(p.origin())||level.getBlockState(p.origin()).is(p.trunk())
                ||saw.miningCost(p.stack())!=p.cost()
                ||saw.getEnergyStored(p.stack())<(p.entireTree()?(long)p.logs().size()*p.cost():p.cost()))return;
        if(p.entireTree())for(var log:p.logs())if(!permitted(level,player,log.pos(),log.expected()))return;
        FELLING.set(true);
        try{
            for(var log:p.logs()){
                var pos=log.pos();
                if(player.getMainHandItem()!=p.stack()||!saw.powered(p.stack())||saw.miningCost(p.stack())!=p.cost())break;
                if(!permitted(level,player,pos,log.expected())){if(p.entireTree())break;else continue;}
                // Never bypass the normal player harvest/NeoForge break-event pipeline.
                if(!player.gameMode.destroyBlock(pos)||level.getBlockState(pos).is(log.expected()))break;
            }
        }finally{FELLING.remove();}
    }
    private static TreeDetector.Point point(BlockPos p){return new TreeDetector.Point(p.getX(),p.getY(),p.getZ());}
    private static BlockPos pos(TreeDetector.Point p){return new BlockPos(p.x(),p.y(),p.z());}
}
