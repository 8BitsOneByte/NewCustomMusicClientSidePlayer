package org.exmple.newcustommusicclientsideplayer.mixin.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.exmple.newcustommusicclientsideplayer.client.bootstrap.NewcustommusicclientsideplayerClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
public abstract class GameKeyMappingMixin {
    @Inject(method = "click", at = @At("RETURN"))
    private static void newcustommusicclientsideplayer$captureChord(InputConstants.Key key, CallbackInfo ci) {
        // Fabric checks the modifier context again when consuming the click.
        NewcustommusicclientsideplayerClient.captureGameKillClick(key);
    }
}
