package com.aamoreadditions.chainsaw;

import java.util.Set;

/** Common log/wood variants within a wood species, not a global wood vein. */
public final class TreeWoodFamily {
    private TreeWoodFamily(){}
    public record Wood(String id,Set<String> tags){}
    private static String namedFamily(String id){
        for(String suffix:new String[]{"_log","_wood","_stem","_hyphae"}){
            if(id.endsWith(suffix))return id.substring(0,id.length()-suffix.length());
        }
        return null;
    }
    public static boolean matches(Wood a,Wood b){
        if(a.id.equals(b.id))return true;
        String af=namedFamily(a.id),bf=namedFamily(b.id);
        if(af!=null&&af.equals(bf))return true;
        // Explicit family tags support nonstandard IDs and cross-namespace
        // variants. Generic #minecraft:logs / #logs_that_burn never qualify.
        for(String tag:a.tags){
            if(!b.tags.contains(tag))continue;
            for(String suffix:new String[]{"_logs","_woods","_stems","_hyphae"}){
                if(!tag.endsWith(suffix))continue;
                String family=tag.substring(0,tag.length()-suffix.length());
                if(family.equals(af)||family.equals(bf))return true;
            }
        }
        return false;
    }
}
