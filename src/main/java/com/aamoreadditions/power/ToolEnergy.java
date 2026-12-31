package com.aamoreadditions.power;

import net.minecraft.core.component.DataComponentType;
import net.neoforged.neoforge.common.MutableDataComponentHolder;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;

/** Shared AA drill/chainsaw charge-in policy. Only the stored FE component is
 * persisted; receive limit and extraction limit are supplied by the capability. */
public final class ToolEnergy {
    public static final int MAX_RECEIVE=5000;
    private ToolEnergy(){}
    public static ComponentEnergyStorage storage(MutableDataComponentHolder stack,
            DataComponentType<Integer> component,int capacity,int maxExtract){
        return new ComponentEnergyStorage(stack,component,capacity,MAX_RECEIVE,maxExtract);
    }
}
