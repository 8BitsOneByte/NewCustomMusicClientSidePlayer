package org.exmple.newcustommusicclientsideplayer.mixin.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.exmple.newcustommusicclientsideplayer.client.bootstrap.NewcustommusicclientsideplayerClient;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class MenuKeyboardMixin {
    @Shadow @Final private Minecraft minecraft;
    @Unique private Screen newcustommusicclientsideplayer$consumedKeyScreen;

    @Inject(method = "keyPress", at = @At("HEAD"))
    private void newcustommusicclientsideplayer$resetTypedCharacter(long window, int action, KeyEvent event, CallbackInfo ci) {
        newcustommusicclientsideplayer$consumedKeyScreen = null;
    }

    @Inject(method = "keyPress", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;afterKeyboardAction()V", shift = At.Shift.AFTER), cancellable = true)
    private void newcustommusicclientsideplayer$handleMenuKey(long window, int action, KeyEvent event, CallbackInfo ci) {
        Screen screen = minecraft.gui.screen();
        if (NewcustommusicclientsideplayerClient.handleMenuKey(minecraft, screen, event, action == InputConstants.PRESS && !event.repeat())) {
            newcustommusicclientsideplayer$consumedKeyScreen = minecraft.gui.screen();
            ci.cancel();
        }
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void newcustommusicclientsideplayer$skipShortcutCharacter(long window, CharacterEvent event, CallbackInfo ci) {
        if (newcustommusicclientsideplayer$consumedKeyScreen != null && window == minecraft.getWindow().handle()
                && newcustommusicclientsideplayer$consumedKeyScreen == minecraft.gui.screen()) {
            newcustommusicclientsideplayer$consumedKeyScreen = null;
            ci.cancel();
        }
    }
}
