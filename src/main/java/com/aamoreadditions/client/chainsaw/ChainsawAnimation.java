package com.aamoreadditions.client.chainsaw;

import com.aamoreadditions.client.drill.DrillAnimationState;
import org.joml.Matrix4f;

/** Isolated chainsaw first-person pose. All translations in model pixels. */
public final class ChainsawAnimation {
    public static final float ATTACK_TICKS=20f/1.2f;
    public static final float CHOP_TICKS=4f;
    public static final float CHOP_END_PITCH=-25f, CHOP_END_ROLL=39f, CHOP_END_YAW=29f;
    public static final float BASE_X=5.8f,BASE_Y=-8.9f,BASE_Z=-17.7f;
    public static final float BASE_PITCH=22f,BASE_YAW=9f,BASE_ROLL=-12f;
    public record Pose(float x,float y,float z,float pitch,float yaw,float roll,float chain,float hatch,float lift) {
        public Matrix4f matrix(boolean right) {
            float sign=right?1:-1;
            return new Matrix4f().translation(sign*x,y,z).rotateY(rad(sign*yaw))
                    .rotateX(rad(pitch)).rotateZ(rad(roll)).translate(-7,-8,-8);
        }
    }
    public record Inputs(boolean holding, int slot, boolean mining, boolean charge, boolean jump, boolean upgrade, boolean powered) {}
    private final DrillAnimationState upgradeAnimation=new DrillAnimationState();
    private float mine,prevMine,charge,prevCharge,jump,prevJump,upgrade,prevUpgrade;
    private float chain,prevChain,velocity,prevVelocity;
    private int ticks;
    private float attack=-1,prevAttack=-1,attackAir;
    private int slot=-1;
    public void reset() {slot=-1;mine=prevMine=charge=prevCharge=jump=prevJump=upgrade=prevUpgrade=chain=prevChain=velocity=prevVelocity=0;ticks=0;attack=prevAttack=-1;attackAir=0;upgradeAnimation.resetImmediate();}
    public boolean attacking(){return attack>=0;}
    public void triggerAttack(){if(attack<0){attack=prevAttack=0;attackAir=jump;}}
    private static float step(float value,boolean target,float rate){return target?Math.min(1,value+rate):Math.max(0,value-rate);}
    private static float mix(float a,float b,float p){return a+(b-a)*p;}
    private static float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    private static float rad(float d){return (float)Math.toRadians(d);}
    public void tick(Inputs in) {
        if(!in.holding()){reset();return;}
        if(slot!=in.slot()){reset();slot=in.slot();}
        ticks++;prevVelocity=velocity;
        prevMine=mine;prevCharge=charge;prevJump=jump;prevUpgrade=upgrade;prevAttack=attack;prevChain=chain;
        mine=step(mine,in.mining()&&!in.charge()&&!in.upgrade(),.23f);
        charge=step(charge,in.charge()&&!in.upgrade(),.25f);
        jump=step(jump,in.jump()&&!in.mining()&&!in.charge()&&!in.upgrade(),.25f);
        upgrade=step(upgrade,in.upgrade(),.2f);
        if(attack>=0){attack++;if(attack>=ATTACK_TICKS)attack=-1;}
        if(in.upgrade()||in.charge()||in.mining()) {attack=prevAttack=-1;}
        float target=in.charge()?3.7f:in.powered()?(in.mining()?3.7f:.25f):(in.mining()?.25f:0f);
        velocity+=Math.max(-.65f,Math.min(.65f,target-velocity));
        chain+=velocity;
        if(chain>ChainsawGeometry.TRACK_LENGTH*100) {chain-=ChainsawGeometry.TRACK_LENGTH*100;prevChain-=ChainsawGeometry.TRACK_LENGTH*100;}
        upgradeAnimation.tick(new DrillAnimationState.Inputs(true,in.slot(),"chainsaw",false,false,in.upgrade(),false,0,false,0,in.powered()));
    }
    public Pose sample(float partial) {
        float p=Math.max(0,Math.min(1,partial));
        float m=smooth(mix(prevMine,mine,p)),c=smooth(mix(prevCharge,charge,p)),j=smooth(mix(prevJump,jump,p)),u=smooth(mix(prevUpgrade,upgrade,p));
        m*=1-u;c*=1-u;j*=(1-m)*(1-c)*(1-u);
        float x=BASE_X,y=BASE_Y,z=BASE_Z,pitch=BASE_PITCH,yaw=BASE_YAW,roll=BASE_ROLL;
        // Mining rolls the left loop upward. Right click instead retains the ready orientation.
        roll+=(-90-BASE_ROLL)*m;z-=3.05f*m+2.6f*c;
        y-=1.45f*m+1.3f*c;pitch+=2*m+2*c;
        // Small mechanical vibration only on the tool/arms, never the camera.
        float v=m*Math.min(1f,mix(prevVelocity,velocity,p)/3.7f);
        double phase=(ticks-1+p)*2.9;
        x+=v*.11f*(float)Math.sin(phase);y+=v*.16f*(float)Math.cos(phase*1.37);
        roll+=v*.35f*(float)Math.sin(phase*.81);
        // The rear hand drives a compact forward/downward strike. The tool
        // rotates continuously with the hands: side grip above rear at rest,
        // then below the rear as the blade finishes slightly downward.
        // Untwist only once the tool has descended below the viewport.
        float t=attack>=0?mix(Math.max(0,prevAttack),attack,p):prevAttack>=0?mix(prevAttack,ATTACK_TICKS,p):-1;
        float rotation=0f;
        if(t>=0&&t<ATTACK_TICKS){
            float w=(1-m)*(1-c)*(1-u);
            float recovery=smooth((t-6.8f)/4.7f);
            j=mix(smooth(attackAir),j,recovery);
            float swing=smooth(t/CHOP_TICKS);
            rotation=w*swing*(1-recovery);
            float reach=t<CHOP_TICKS?1-(1-t/CHOP_TICKS)*(1-t/CHOP_TICKS)
                    :1-smooth((t-CHOP_TICKS)/7.0f);
            // One uninterrupted downstroke starts with the wrist rotation.
            // At full rotation the body has already travelled well down;
            // its downward velocity stays positive through the strike.
            float down=Math.min(1f,t/7.1f);
            float bend=(float)Math.sin(Math.PI*down);
            float drop=(18f*smooth(down)-2.6f*bend*bend)
                    *(1-smooth((t-10f)/(ATTACK_TICKS-10f)));
            float pull=t<=CHOP_TICKS||t>=14f?0f:(float)Math.pow(Math.sin((t-CHOP_TICKS)/(14f-CHOP_TICKS)*Math.PI),2);
            z+=w*(-3.45f*reach+5.5f*pull);
            y-=w*drop;
            x-=w*.65f*swing*(1-recovery);
        }
        pitch+=13*j;y+=.35f*j;z+=.75f*j;
        pitch=mix(pitch,CHOP_END_PITCH,rotation);
        roll=mix(roll,CHOP_END_ROLL,rotation);
        yaw=mix(yaw,CHOP_END_YAW,rotation);
        pitch+=22*u;z+=1.8f*u;y+=1.5f*u;roll-=6*u;
        var mechanism=upgradeAnimation.sample(p);
        return new Pose(x,y,z,pitch,yaw,roll,mix(prevChain,chain,p),mechanism.hatchDeg(),mechanism.coreLiftPx());
    }
}
