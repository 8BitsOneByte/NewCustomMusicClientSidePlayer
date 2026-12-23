package org.exmple.newcustommusicclientsideplayer.client.bootstrap;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import java.io.IOException;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Objects;
import org.exmple.newcustommusicclientsideplayer.client.gui.component.CNotificationToast;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import org.exmple.newcustommusicclientsideplayer.client.gui.config.CModConfigScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.exmple.newcustommusicclientsideplayer.client.audio.catalog.CAudioCatalog;
import org.exmple.newcustommusicclientsideplayer.client.audio.catalog.CAudioCatalogReloadListener;
import org.exmple.newcustommusicclientsideplayer.client.config.CModConfig;
import org.exmple.newcustommusicclientsideplayer.client.config.CModConfigRepository;
import org.exmple.newcustommusicclientsideplayer.client.config.CNowPlayingToastMode;
import org.exmple.newcustommusicclientsideplayer.client.customnowplayingtoast.CCustomNowPlayingToast;
import org.exmple.newcustommusicclientsideplayer.client.playback.CPlaybackController;
import org.exmple.newcustommusicclientsideplayer.client.command.CPauseCommand;
import org.exmple.newcustommusicclientsideplayer.client.command.CPlaySoundCommand;
import org.exmple.newcustommusicclientsideplayer.client.command.CPlaylistCommand;
import org.exmple.newcustommusicclientsideplayer.client.command.CResumeCommand;
import org.exmple.newcustommusicclientsideplayer.client.command.CSkipCommand;
import org.exmple.newcustommusicclientsideplayer.client.command.CSkipRandomCommand;
import org.exmple.newcustommusicclientsideplayer.client.command.CStopSoundCommand;
import org.exmple.newcustommusicclientsideplayer.client.gui.utils.CFileDialogUtil;
import org.exmple.newcustommusicclientsideplayer.client.gui.CMainMenuScreen;
import org.exmple.newcustommusicclientsideplayer.client.update.CUpdateChecker;

public class NewcustommusicclientsideplayerClient implements ClientModInitializer {
    public static final String MOD_ID = "newcustommusicclientsideplayer";
    private static final int PLAYLIST_ARROW_SKIP_COOLDOWN_TICKS = 5;
    private static int remainingSkipCooldownTicks;
    private static boolean pendingSessionTermination;
    private static boolean previousTrackKeyHeld;
    private static boolean nextTrackKeyHeld;
    private static CModConfig modConfig = CModConfig.defaults();
    private static boolean modConfigSavePending;
    private static final KeyMapping.Category CUSTOM_KEY_CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "newcustom_music_client_side_player")
    );
    private static final KeyMapping OPEN_MAIN_MENU_KEY = new KeyMapping(
            "key.custommusicclientsideplayer.open_playlist_config",
            InputConstants.KEY_Z,
            CUSTOM_KEY_CATEGORY
    );
    private static final KeyMapping TOGGLE_MENU_HOTKEYS_KEY = shiftedBinding(
            "key.newcustommusicclientsideplayer.toggle_menu_hotkeys", InputConstants.KEY_Z);
    private static final KeyMapping KILL_SESSION_KEY = shiftedBinding(
            "key.newcustommusicclientsideplayer.kill_session", InputConstants.KEY_Y);

    private static KeyMapping shiftedBinding(String name, int keyCode) {
        return new KeyMapping(name, keyCode, CUSTOM_KEY_CATEGORY) {
            @Override
            public Component getTranslatedKeyMessage() {
                Component key = super.getTranslatedKeyMessage();
                return this.isUnbound() ? key : Component.translatable("key.keyboard.left.shift").append(" + ").append(key);
            }
        };
    }
    private static final KeyMapping VOLUME_UP_KEY = new KeyMapping(
            "key.custommusicclientsideplayer.volume_up",
            InputConstants.KEY_UP,
            CUSTOM_KEY_CATEGORY
    );
    private static final KeyMapping VOLUME_DOWN_KEY = new KeyMapping(
            "key.custommusicclientsideplayer.volume_down",
            InputConstants.KEY_DOWN,
            CUSTOM_KEY_CATEGORY
    );
    private static final KeyMapping PREVIOUS_TRACK_KEY = new KeyMapping(
            "key.custommusicclientsideplayer.previous_track",
            InputConstants.KEY_LEFT,
            CUSTOM_KEY_CATEGORY
    );
    private static final KeyMapping NEXT_TRACK_KEY = new KeyMapping(
            "key.custommusicclientsideplayer.next_track",
            InputConstants.KEY_RIGHT,
            CUSTOM_KEY_CATEGORY
    );
    private static final KeyMapping TOGGLE_PAUSE_KEY = new KeyMapping(
            "key.newcustommusicclientsideplayer.toggle_pause",
            InputConstants.KEY_Y,
            CUSTOM_KEY_CATEGORY
    );

    @Override
    public void onInitializeClient() {
        modConfig = new CModConfigRepository().load();
        CPlaybackController.setPlaybackVolumePercent(modConfig.playbackVolumePercent());

        KeyMappingHelper.registerKeyMapping(OPEN_MAIN_MENU_KEY, plainGameBinding(OPEN_MAIN_MENU_KEY, TOGGLE_MENU_HOTKEYS_KEY));
        KeyMappingHelper.registerKeyMapping(TOGGLE_PAUSE_KEY, plainGameBinding(TOGGLE_PAUSE_KEY, KILL_SESSION_KEY));
        KeyMappingHelper.registerKeyMapping(KILL_SESSION_KEY, new KeyMappingContext() {
            public boolean isActive(Minecraft client) {
                return IN_GAME.isActive(client) && InputConstants.isKeyDown(InputConstants.KEY_LSHIFT);
            }

            public boolean conflicts(KeyMappingContext other) {
                return other != KeyMappingContext.of(TOGGLE_PAUSE_KEY) && IN_GAME.conflicts(other);
            }
        });
        KeyMappingHelper.registerKeyMapping(VOLUME_UP_KEY, KeyMappingContext.IN_GAME);
        KeyMappingHelper.registerKeyMapping(VOLUME_DOWN_KEY, KeyMappingContext.IN_GAME);
        KeyMappingHelper.registerKeyMapping(PREVIOUS_TRACK_KEY, KeyMappingContext.IN_GAME);
        KeyMappingHelper.registerKeyMapping(NEXT_TRACK_KEY, KeyMappingContext.IN_GAME);

        KeyMappingHelper.registerKeyMapping(TOGGLE_MENU_HOTKEYS_KEY, KeyMappingContext.IN_SCREEN);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) ->
            ScreenMouseEvents.allowMouseClick(screen).register((current, event) -> {
                if (!canUseMenuBindings(client, current)) return true;
                boolean shifted = InputConstants.isKeyDown(InputConstants.KEY_LSHIFT);
                if (shifted && TOGGLE_MENU_HOTKEYS_KEY.matchesMouse(event)) {
                    toggleMenuHotkeys(current);
                    return false;
                }
                if (modConfig.useModHotkeysInMenu()) {
                    if (shifted && KILL_SESSION_KEY.matchesMouse(event)) {
                        killSession(client);
                        return false;
                    }
                    if (TOGGLE_PAUSE_KEY.matchesMouse(event)) {
                        handleTogglePauseKey(client);
                        return false;
                    }
                }
                return true;
            }));

        CPlaySoundCommand.register();
        CPauseCommand.register();
        CResumeCommand.register();
        CStopSoundCommand.register();
        CSkipCommand.register();
        CSkipRandomCommand.register();
        CPlaylistCommand.register();
        org.exmple.newcustommusicclientsideplayer.client.command.CTrackSourceCommand.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (remainingSkipCooldownTicks > 0) remainingSkipCooldownTicks--;
            if (pendingSessionTermination) {
                pendingSessionTermination = false;
                killSession(client);
            }
            CPlaybackController.tick(client);

            while (OPEN_MAIN_MENU_KEY.consumeClick()) {
                if (client.level != null && client.gui.screen() == null) {
                    client.gui.setScreen(new CMainMenuScreen(client.gui.screen()));
                }
            }

            while (VOLUME_UP_KEY.consumeClick()) {
                if (client.gui.screen() == null) {
                    showVolumeAdjustFeedback(
                        client,
                        adjustPlaybackVolume(CModConfig.PLAYBACK_VOLUME_SHORTCUT_STEP_PERCENT)
                    );
                }
            }

            while (VOLUME_DOWN_KEY.consumeClick()) {
                if (client.gui.screen() == null) {
                    showVolumeAdjustFeedback(
                        client,
                        adjustPlaybackVolume(-CModConfig.PLAYBACK_VOLUME_SHORTCUT_STEP_PERCENT)
                    );
                }
            }


            while (TOGGLE_PAUSE_KEY.consumeClick()) {
                if (client.gui.screen() == null) handleTogglePauseKey(client);
            }

            boolean previousDown = PREVIOUS_TRACK_KEY.isDown();
            if (previousDown && !previousTrackKeyHeld && client.gui.screen() == null) {
                handlePlaylistArrowSkip(client, -1);
            }
            previousTrackKeyHeld = previousDown;
            while (PREVIOUS_TRACK_KEY.consumeClick()) {
            }

            boolean nextDown = NEXT_TRACK_KEY.isDown();
            if (nextDown && !nextTrackKeyHeld && client.gui.screen() == null) {
                handlePlaylistArrowSkip(client, 1);
            }
            nextTrackKeyHeld = nextDown;
            while (NEXT_TRACK_KEY.consumeClick()) {
            }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            CAudioCatalog.getInstance().close();
            CFileDialogUtil.shutdown();
            CPlaybackController.onClientStopping(client);
            if (modConfigSavePending) {
                try {
                    new CModConfigRepository().save(modConfig);
                    modConfigSavePending = false;
                } catch (Exception ignored) {
                }
            }
        });

        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                Identifier.fromNamespaceAndPath(MOD_ID, "cplaysound_stop_on_reload"),
                new ResourceManagerReloadListener() {
                    @Override
                    public void onResourceManagerReload(ResourceManager resourceManager) {
                        CPlaybackController.stop();
                    }
                }
        );

        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                Identifier.fromNamespaceAndPath(MOD_ID, "audio_catalog"),
                new CAudioCatalogReloadListener(CAudioCatalog.getInstance())
        );

        CUpdateChecker.initialize(modConfig.checkForUpdates());
    }

    public static void captureGameKillClick(InputConstants.Key key) {
        if (KILL_SESSION_KEY.matches(key) && KILL_SESSION_KEY.consumeClick()) {
            pendingSessionTermination = true;
        }
    }

    private static KeyMappingContext plainGameBinding(KeyMapping plain, KeyMapping shifted) {
        return new KeyMappingContext() {
            public boolean isActive(Minecraft client) {
                return IN_GAME.isActive(client) && !(InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                    && KeyMappingHelper.getBoundKeyOf(plain).equals(KeyMappingHelper.getBoundKeyOf(shifted)));
            }

            public boolean conflicts(KeyMappingContext other) {
                return other != KeyMappingContext.of(shifted) && IN_GAME.conflicts(other);
            }
        };
    }

    public static Component menuHotkeyToggleLabel() {
        return TOGGLE_MENU_HOTKEYS_KEY.getTranslatedKeyMessage();
    }

    private static boolean canUseMenuBindings(Minecraft client, Screen screen) {
        return screen != null && client.gui.overlay() == null
            && !(screen instanceof KeyBindsScreen bindings && bindings.selectedKey != null);
    }

    public static boolean handleMenuKey(Minecraft client, Screen screen, KeyEvent event, boolean firstPress) {
        if (!canUseMenuBindings(client, screen)) return false;
        boolean shifted = event.hasShiftDown() && InputConstants.isKeyDown(InputConstants.KEY_LSHIFT);
        boolean toggleChord = shifted && TOGGLE_MENU_HOTKEYS_KEY.matches(event);
        CMenuHotkeyAction action = CMenuHotkeyAction.forPress(event.key(), toggleChord,
            modConfig.useModHotkeysInMenu(), TOGGLE_PAUSE_KEY.matches(event), shifted && KILL_SESSION_KEY.matches(event),
            screen instanceof TitleScreen && OPEN_MAIN_MENU_KEY.matches(event));
        if (action == CMenuHotkeyAction.PASS) return false;
        if (firstPress) {
            switch (action) {
                case TOGGLE -> toggleMenuHotkeys(screen);
                case PAUSE -> handleTogglePauseKey(client);
                case KILL -> killSession(client);
                case VOLUME_UP, VOLUME_DOWN -> {
                    int step = CModConfig.PLAYBACK_VOLUME_SHORTCUT_STEP_PERCENT;
                    showVolumeAdjustFeedback(client, adjustPlaybackVolume(action == CMenuHotkeyAction.VOLUME_UP ? step : -step));
                    CModConfigScreen.acceptMenuShortcutSettings(screen, modConfig);
                }
                case PREVIOUS, NEXT -> handlePlaylistArrowSkip(client, action == CMenuHotkeyAction.PREVIOUS ? -1 : 1);
                case OPEN -> client.gui.setScreen(new CMainMenuScreen(screen));
            }
        }
        return true;
    }

    private static void toggleMenuHotkeys(Screen screen) {
        boolean enabled = !modConfig.useModHotkeysInMenu();
        CModConfig next = modConfig.withUseModHotkeysInMenu(enabled);
        try {
            saveAndApplyModConfig(new CModConfigRepository(), next, false);
        } catch (IOException | RuntimeException exception) {
            org.slf4j.LoggerFactory.getLogger(MOD_ID).warn("{}", exception.toString());
            return;
        }
        CModConfigScreen.acceptMenuShortcutSettings(screen, next);
        String key = "toast.newcustommusicclientsideplayer.hotkeys." + (enabled ? "enabled" : "disabled");
        CNotificationToast.Kind kind = enabled ? CNotificationToast.Kind.MENU_HOTKEYS_ENABLED : CNotificationToast.Kind.MENU_HOTKEYS_DISABLED;
        CNotificationToast.show(Minecraft.getInstance(), kind, Component.translatable(key),
            Component.translatable(key + ".detail", menuHotkeyToggleLabel()));
    }

    public static void saveAndApplyModConfig(CModConfigRepository repository, CModConfig config) throws IOException {
        saveAndApplyModConfig(repository, config, true);
    }

    private static void saveAndApplyModConfig(CModConfigRepository repository, CModConfig config, boolean refreshUpdateCheck)
            throws IOException {
        repository.save(config);
        applyModConfig(config, refreshUpdateCheck);
    }

    public static CModConfig getModConfig() {
        return modConfig;
    }

    public static void applyModConfig(CModConfig config) {
        applyModConfig(config, true);
    }

    private static void applyModConfig(CModConfig config, boolean refreshUpdateCheck) {
        modConfig = Objects.requireNonNull(config, "config");
        modConfigSavePending = false;
        if (modConfig.nowPlayingToastMode() == CNowPlayingToastMode.OFF) {
            CCustomNowPlayingToast.dismiss(Minecraft.getInstance());
        }
        CPlaybackController.setPlaybackVolumePercent(modConfig.playbackVolumePercent());
        if (refreshUpdateCheck) CUpdateChecker.applyCheckForUpdates(modConfig.checkForUpdates());
    }

    private static CPlaybackController.VolumeAdjustResult adjustPlaybackVolume(int stepPercent) {
        CPlaybackController.VolumeAdjustResult result = CPlaybackController.adjustPlaybackVolume(stepPercent);
        if (result != CPlaybackController.VolumeAdjustResult.UPDATED) {
            return result;
        }

        modConfig = modConfig.withPlaybackVolumePercent(CPlaybackController.getPlaybackVolumePercent());
        try {
            new CModConfigRepository().save(modConfig);
            modConfigSavePending = false;
        } catch (Exception ignored) {
            modConfigSavePending = true;
        }
        return result;
    }

    private static void showVolumeAdjustFeedback(Minecraft client, CPlaybackController.VolumeAdjustResult result) {
        Component message;
        switch (result) {
            case UPDATED -> message = Component.translatable("message.custommusicclientsideplayer.current_volume", CPlaybackController.getPlaybackVolumePercent())
                    .withStyle(ChatFormatting.GREEN);
            case ALREADY_MUTED -> message = Component.translatable("message.custommusicclientsideplayer.already_muted").withStyle(ChatFormatting.RED);
            case ALREADY_MAX -> message = Component.translatable("message.custommusicclientsideplayer.already_max_volume").withStyle(ChatFormatting.GREEN);
            default -> {
                return;
            }
        }

        playbackFeedback(client, message, false);
    }

    private static void handleTogglePauseKey(Minecraft client) {
        CPlaybackController.PauseResult result = CPlaybackController.togglePause();
        Component message = switch (result) {
            case PAUSED -> Component.translatable("message.newcustommusicclientsideplayer.pause.paused").withStyle(ChatFormatting.RED);
            case RESUMED -> Component.translatable("message.newcustommusicclientsideplayer.pause.resumed").withStyle(ChatFormatting.GREEN);
            case NO_PLAYBACK, NOT_PAUSED -> Component.translatable("message.newcustommusicclientsideplayer.pause.no_playback").withStyle(ChatFormatting.RED);
        };
        playbackFeedback(client, message, result == CPlaybackController.PauseResult.PAUSED
            || result == CPlaybackController.PauseResult.RESUMED);
    }

    private static void playbackFeedback(Minecraft client, Component message, boolean chat) {
        if (client.level == null) {
            CNotificationToast.show(client, CNotificationToast.Kind.PLAYBACK, message, Component.empty());
        } else if (client.player != null) {
            client.player.sendOverlayMessage(message);
            if (chat) client.player.sendSystemMessage(message);
        }
    }

    public static boolean killSession(Minecraft client) {
        if (!CPlaybackController.hasCurrentSession()) {
            playbackFeedback(client, Component.translatable("message.newcustommusicclientsideplayer.pause.no_playback")
                .withStyle(ChatFormatting.RED), false);
            return false;
        }
        CPlaybackController.stop();
        if (client.level == null) {
            CNotificationToast.show(client, CNotificationToast.Kind.KILL, Component.translatable("toast.newcustommusicclientsideplayer.killed"),
                Component.translatable("toast.newcustommusicclientsideplayer.killed.detail"));
        } else {
            playbackFeedback(client, Component.translatable("message.newcustommusicclientsideplayer.killed").withStyle(ChatFormatting.RED), true);
        }
        return true;
    }

    private static void handlePlaylistArrowSkip(Minecraft client, int offset) {
        if (!CPlaybackController.isPlaylistModeActive()) {
            return;
        }

        if (remainingSkipCooldownTicks > 0) return;
        remainingSkipCooldownTicks = PLAYLIST_ARROW_SKIP_COOLDOWN_TICKS;

        boolean loopEnabled = CPlaybackController.isPlaylistLoopEnabled();
        CPlaybackController.SkipResult result = CPlaybackController.skipPlaylistBy(offset);


        if (loopEnabled) {
            return;
        }

        if (result == CPlaybackController.SkipResult.OUT_OF_BOUNDARY) {
            Component boundaryMessage = offset < 0
                    ? Component.translatable("message.custommusicclientsideplayer.already_first_track").withStyle(ChatFormatting.RED)
                    : Component.translatable("message.custommusicclientsideplayer.already_last_track").withStyle(ChatFormatting.RED);
            playbackFeedback(client, boundaryMessage, false);
        }
    }
}
