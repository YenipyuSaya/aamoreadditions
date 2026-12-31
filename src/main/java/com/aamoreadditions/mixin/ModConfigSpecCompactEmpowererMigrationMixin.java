package com.aamoreadditions.mixin;

import com.aamoreadditions.config.CompactEmpowererConfigMigration;
import com.electronwill.nightconfig.core.CommentedConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * NeoForge corrects (and rewrites) config files before any mod event can see them, and correction drops
 * unknown keys. This runs the Compact Empowerer legacy-key migration at the start of the correction pass
 * that rewrites the file, so old {@code casing_cross} values are moved instead of discarded.
 */
@Mixin(value = ModConfigSpec.class, remap = false)
public abstract class ModConfigSpecCompactEmpowererMigrationMixin {
    @Inject(method = "correct(Lcom/electronwill/nightconfig/core/CommentedConfig;Lcom/electronwill/nightconfig/core/ConfigSpec$CorrectionListener;Lcom/electronwill/nightconfig/core/ConfigSpec$CorrectionListener;)I",
            at = @At("HEAD"), remap = false)
    private void aamoreadditions$migrateCompactEmpowerer(CommentedConfig config, com.electronwill.nightconfig.core.ConfigSpec.CorrectionListener listener,
                                                          com.electronwill.nightconfig.core.ConfigSpec.CorrectionListener commentListener, CallbackInfoReturnable<Integer> cir) {
        Object self = this;
        if (self == com.aamoreadditions.effect.UpgradeConfig.SPEC || self == com.aamoreadditions.upgrade.UpgradeStartup.SPEC) {
            CompactEmpowererConfigMigration.migrate(config);
        }
    }
}
