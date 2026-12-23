package org.exmple.newcustommusicclientsideplayer.client.gui.component;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class CNotificationToast implements Toast {
    private static final Identifier BACKGROUND_SPRITE = Identifier.withDefaultNamespace("toast/advancement");
    private static final int WIDTH = 160;
    private static final int HEIGHT = 32;
    private static final int ICON_X = 8;
    private static final int ICON_Y = 8;
    private static final int TEXT_X = 30;
    private static final int TITLE_Y = 7;
    private static final int DESCRIPTION_Y = 18;
    private static final int TEXT_WIDTH = 125;
    private static final int SUCCESS_TITLE_COLOR = -256;
    private static final int FAILURE_TITLE_COLOR = 0xFFFF5555;
    private static final int DESCRIPTION_COLOR = -1;
    private static final int DISPLAY_TIME_MS = 5000;
    private static final String ELLIPSIS = "...";

    private Kind kind;
    private Component title;
    private Component description;
    private int toastWidth;
    private long lastChanged;
    private boolean changed = true;
    private Toast.Visibility wantedVisibility = Toast.Visibility.HIDE;

    private CNotificationToast(Font font, Kind kind, Component title, Component description) {
        this.reset(font, kind, title, description);
    }

    public static void show(Minecraft client, Kind kind, Component title, Component description) {
        ToastManager toastManager = client.gui.toastManager();
        CNotificationToast toast = toastManager.getToast(CNotificationToast.class, kind.token());
        if (toast == null) {
            toastManager.addToast(new CNotificationToast(client.font, kind, title, description));
            return;
        }

        toast.reset(client.font, kind, title, description);
    }

    private void reset(Font font, Kind kind, Component title, Component description) {
        this.kind = kind;
        this.title = title;
        this.description = description;
        this.toastWidth = switch (this.kind) {
            case SUCCESS, FAILURE -> WIDTH;
            default -> Math.max(WIDTH, TEXT_X + 6 + Math.max(font.width(title), font.width(description)));
        };
        this.changed = true;
    }

    @Override
    public Toast.Visibility getWantedVisibility() {
        return this.wantedVisibility;
    }

    @Override
    public void update(ToastManager toastManager, long time) {
        if (this.changed) {
            this.lastChanged = time;
            this.changed = false;
        }

        double visibleDuration = DISPLAY_TIME_MS * toastManager.getNotificationDisplayTimeMultiplier();
        this.wantedVisibility = time - this.lastChanged < visibleDuration
            ? Toast.Visibility.SHOW
            : Toast.Visibility.HIDE;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long time) {
        graphics.blitSprite(GuiPipeline.TEXTURED, BACKGROUND_SPRITE, 0, 0, this.width(), this.height());
        graphics.text(font, fitToWidth(font, this.title.getString(), this.width() - WIDTH + TEXT_WIDTH), TEXT_X, this.description.getString().isEmpty() ? 12 : TITLE_Y, this.titleColor(), false);
        graphics.text(font, fitToWidth(font, this.description.getString(), this.width() - WIDTH + TEXT_WIDTH), TEXT_X, DESCRIPTION_Y, DESCRIPTION_COLOR, false);
        if (Minecraft.getInstance().level == null) {
            graphics.blit(GuiPipeline.TEXTURED, this.kind.texture, ICON_X, ICON_Y, 0, 0, 16, 16, 16, 16);
        } else {
            graphics.fakeItem(new ItemStack(this.kind.item), ICON_X, ICON_Y);
        }
    }

    @Override
    public Object getToken() {
        return this.kind.token();
    }

    @Override
    public int width() {
        return this.toastWidth;
    }

    @Override
    public int height() {
        return HEIGHT;
    }

    private int titleColor() {
        return this.kind == Kind.FAILURE ? FAILURE_TITLE_COLOR : SUCCESS_TITLE_COLOR;
    }

    private static String fitToWidth(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }

        int ellipsisWidth = font.width(ELLIPSIS);
        if (ellipsisWidth >= maxWidth) {
            return font.plainSubstrByWidth(ELLIPSIS, maxWidth);
        }

        return font.plainSubstrByWidth(text, maxWidth - ellipsisWidth) + ELLIPSIS;
    }

    public enum Kind {
        SUCCESS(Items.WRITTEN_BOOK, "item/written_book"),
        FAILURE(Items.BARRIER, "item/barrier"),
        MENU_HOTKEYS_ENABLED(Items.STRUCTURE_VOID, "item/structure_void"),
        MENU_HOTKEYS_DISABLED(Items.BARRIER, "item/barrier"),
        PLAYBACK(Items.JUKEBOX, "block/jukebox_side"),
        KILL(Items.COMMAND_BLOCK_MINECART, "item/command_block_minecart");

        final Item item;
        final Identifier texture;

        Kind(Item item, String texture) {
            this.item = item;
            this.texture = Identifier.withDefaultNamespace("textures/" + texture + ".png");
        }

        Kind token() {
            return this == MENU_HOTKEYS_DISABLED ? MENU_HOTKEYS_ENABLED : this;
        }
    }
}
