package org.exmple.newcustommusicclientsideplayer.client.gui.playlist;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractTextAreaWidget;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import org.exmple.newcustommusicclientsideplayer.client.gui.dialog.CMessageDialogScreen;
import org.exmple.newcustommusicclientsideplayer.client.gui.utils.CTextWrapper;
import org.exmple.newcustommusicclientsideplayer.client.storage.CPlaylistRepository.RecoveryNotice;
import org.exmple.newcustommusicclientsideplayer.client.storage.CTrackSourceType;
import org.slf4j.LoggerFactory;

final class CPlaylistRecoveryScreen extends CMessageDialogScreen {
    private static final String KEY = "screen.custommusicclientsideplayer.playlist_recovery.";
    private final Path file;
    private RecoveryMessage panel;

    CPlaylistRecoveryScreen(Screen parent, RecoveryNotice notice) {
        super(parent, Component.translatable(KEY + "title"), description(notice), null, List.of(),
            CommonComponents.GUI_BACK, () -> Minecraft.getInstance().gui.setScreen(parent), null, null);
        this.file = notice.file();
    }

    private static Component description(RecoveryNotice notice) {
        var groups = Component.empty();
        for (var source : List.of(CTrackSourceType.OGG_RESOURCE, CTrackSourceType.SOUND_EVENT)) {
            if (!notice.groups().contains(source)) continue;
            if (!groups.getSiblings().isEmpty()) groups.append(Component.translatable(KEY + "separator"));
            groups.append(Component.literal(source.name()).withStyle(
                source == CTrackSourceType.OGG_RESOURCE ? ChatFormatting.GOLD : ChatFormatting.GREEN));
        }
        String result = notice.recovered() ? "success" : "failure";
        return Component.translatable(KEY + result + (notice.groups().size() == 1 ? ".one" : ".both"), groups);
    }

    @Override
    protected void addMessage(LinearLayout content) {
        this.panel = content.addChild(new RecoveryMessage(this.font, this.message(), this.file, this.messageWidth()),
            settings -> settings.padding(MESSAGE_PADDING));
    }

    @Override
    protected void repositionElements() {
        if (this.panel.getWidth() != this.messageWidth()) {
            this.rebuildWidgets();
            return;
        }
        super.repositionElements();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (this.panel.overPath(graphics.mouseX(), graphics.mouseY())) {
            graphics.setTooltipForNextFrame(this.panel.tooltip, graphics.mouseX(), graphics.mouseY());
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.panel.overPath(event.x(), event.y())) {
            if (event.isRightMouse()) {
                this.minecraft.keyboardHandler.setClipboard(this.file.toString());
                return true;
            }
            if (event.isLeftMouse()) {
                CompletableFuture.runAsync(() -> reveal(this.file));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private static void reveal(Path file) {
        try {
            Path directory = file.getParent();
            if (directory == null || !Files.isDirectory(directory)) return;
            ProcessBuilder command = switch (Util.getPlatform()) {
                case WINDOWS -> {
                    String explorer = Path.of(System.getenv("SystemRoot"), "explorer.exe").toString();
                    yield Files.isRegularFile(file)
                        ? new ProcessBuilder(explorer, "/select,", file.toString())
                        : new ProcessBuilder(explorer, directory.toString());
                }
                case OSX -> new ProcessBuilder("open", directory.toString());
                default -> new ProcessBuilder("xdg-open", directory.toString());
            };
            command.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        } catch (IOException | SecurityException exception) {
            LoggerFactory.getLogger(CPlaylistRecoveryScreen.class).warn("{}", exception.toString());
        }
    }

    private static final class RecoveryMessage extends AbstractTextAreaWidget {
        private final Font font;
        private final List<FormattedCharSequence> body;
        private final List<FormattedCharSequence> path;
        private final List<FormattedCharSequence> highlighted;
        private final List<FormattedCharSequence> tooltip;

        RecoveryMessage(Font font, Component body, Path file, int width) {
            super(0, 0, width, 0, Component.empty().append(body).append("\n").append(file.toString()),
                defaultSettings(font.lineHeight));
            this.font = font;
            int textWidth = width - this.totalInnerPadding();
            this.body = CTextWrapper.wrap(font, body, textWidth).stream().map(Component::getVisualOrderText).toList();
            List<Component> pathLines = CTextWrapper.wrapPath(font, file.toString(), textWidth);
            this.path = pathLines.stream()
                .map(line -> line.copy().withStyle(ChatFormatting.AQUA).getVisualOrderText()).toList();
            this.highlighted = pathLines.stream()
                .map(line -> line.copy().withStyle(ChatFormatting.YELLOW, ChatFormatting.UNDERLINE).getVisualOrderText()).toList();
            this.tooltip = List.of(hint("open", "left"), hint("copy", "right"));
            this.setHeight(Math.min(MAX_VISIBLE_LIST_ROWS * font.lineHeight, this.getInnerHeight()) + this.totalInnerPadding());
        }

        private static FormattedCharSequence hint(String action, String button) {
            return Component.translatable(KEY + action,
                Component.translatable(KEY + button).withStyle(ChatFormatting.AQUA))
                .withStyle(ChatFormatting.WHITE).getVisualOrderText();
        }

        @Override
        protected int getInnerHeight() {
            return (this.body.size() + this.path.size()) * this.font.lineHeight;
        }

        boolean overPath(double x, double y) {
            if (!this.isMouseOver(x, y) || x < this.getInnerLeft() || x >= this.getRight() - this.innerPadding()) return false;
            double distance = y + this.scrollAmount() - this.getInnerTop() - this.body.size() * this.font.lineHeight;
            int row = (int) Math.floor(distance / this.font.lineHeight);
            return row >= 0 && row < this.path.size() && x < this.getInnerLeft() + this.font.width(this.path.get(row));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics) {
            int x = this.getInnerLeft();
            int y = this.getInnerTop();
            for (var line : this.body) {
                graphics.text(this.font, line, x, y, 0xFFFFFFFF, false);
                y += this.font.lineHeight;
            }
            boolean hovered = this.overPath(graphics.mouseX(), graphics.mouseY());
            for (var line : hovered ? this.highlighted : this.path) {
                graphics.text(this.font, line, x, y, 0xFFFFFFFF, false);
                y += this.font.lineHeight;
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            output.add(NarratedElementType.TITLE, this.getMessage());
        }
    }
}
