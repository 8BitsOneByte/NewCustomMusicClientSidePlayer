package org.exmple.newcustommusicclientsideplayer.client.gui.playlist;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.SelectableEntry;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.exmple.newcustommusicclientsideplayer.client.gui.component.CDropdownGeometry.ExpansionDirection;
import org.exmple.newcustommusicclientsideplayer.client.gui.component.CDropdownScreenCoordinator;
import org.exmple.newcustommusicclientsideplayer.client.gui.component.CDropdownSelector;
import org.exmple.newcustommusicclientsideplayer.client.gui.component.CNotificationToast;
import org.exmple.newcustommusicclientsideplayer.client.gui.track.CTrackSourcePresentation;
import org.exmple.newcustommusicclientsideplayer.client.gui.utils.CListNameRenderer;
import org.exmple.newcustommusicclientsideplayer.client.playback.CPlaybackController;
import org.exmple.newcustommusicclientsideplayer.client.storage.CPlaylistRepository;
import org.exmple.newcustommusicclientsideplayer.client.storage.CTrackNameRepository;
import org.exmple.newcustommusicclientsideplayer.client.bootstrap.NewcustommusicclientsideplayerClient;

import org.exmple.newcustommusicclientsideplayer.client.storage.CTrackSourceType;
import org.exmple.newcustommusicclientsideplayer.client.storage.CPlaylistData;

public class CPlaylistEditorScreen extends Screen {
    private static final int LIST_WIDTH = 200;
    private static final int NAMESPACE_SELECTOR_WIDTH = 120;
    private static final int NAMESPACE_SELECTOR_HEIGHT = 20;
    private static final int MAX_VISIBLE_NAMESPACES = 6;
    private static final int COLOR_TEXT_WHITE = -1;
    private static final int COLOR_TEXT_GRAY = -8355712;
    private static final int COLOR_INCOMPATIBLE_ROW = -8978432;
    private static final Component UNKNOWN_NAMESPACE_TOOLTIP = Component.translatable("screen.custommusicclientsideplayer.common.unknown_namespace_track");
    private static final Component UNPLAYABLE_TRACK_TOOLTIP = Component.translatable("screen.custommusicclientsideplayer.common.unplayable_track");
    private static final Component SEARCH_HINT = Component.translatable("screen.custommusicclientsideplayer.playlist_editor.search_sound_id").withStyle(EditBox.SEARCH_HINT_STYLE);
    private static final Component AVAILABLE_TITLE = Component.translatable("screen.custommusicclientsideplayer.playlist_editor.available_sounds");
    private static final Identifier MC_MUS_ICON = Identifier.fromNamespaceAndPath(NewcustommusicclientsideplayerClient.MOD_ID, "textures/gui/mc_mus_icon.png");
    private static final Identifier OTHER_MUS_ICON = Identifier.fromNamespaceAndPath(NewcustommusicclientsideplayerClient.MOD_ID, "textures/gui/other_mus_icon.png");
    private static final Identifier SELECT_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("transferable_list/select_highlighted");
    private static final Identifier SELECT_SPRITE = Identifier.withDefaultNamespace("transferable_list/select");
    private static final Identifier UNSELECT_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("transferable_list/unselect_highlighted");
    private static final Identifier UNSELECT_SPRITE = Identifier.withDefaultNamespace("transferable_list/unselect");
    private static final Identifier MOVE_UP_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("transferable_list/move_up_highlighted");
    private static final Identifier MOVE_UP_SPRITE = Identifier.withDefaultNamespace("transferable_list/move_up");
    private static final Identifier MOVE_DOWN_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("transferable_list/move_down_highlighted");
    private static final Identifier MOVE_DOWN_SPRITE = Identifier.withDefaultNamespace("transferable_list/move_down");

    private final CTrackSourceType sourceType;
    private final Screen parent;
    private final SaveAction saveAction;
    private final Runnable onSavedSuccess;
    private final String playlistName;
    private final List<Identifier> initialPlaylistSnapshot;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
    private final CDropdownScreenCoordinator dropdownCoordinator =
        new CDropdownScreenCoordinator();
    private Collection<Identifier> catalogResources;
    private List<Identifier> allTracks = List.of();
    private List<String> namespaces = List.of("minecraft");
    private final List<Identifier> playlist = new ArrayList<>();
    private int namespaceIndex = 0;
    private String searchQuery = "";
    private Pattern searchPattern;
    private EditBox searchBox;
    private CDropdownSelector<String> namespaceSelector;
    private Button renamePlaylistButton;
    private Button doneButton;
    private boolean saveInProgress;
    private IdentifierSelectionList availableSoundList;
    private IdentifierSelectionList playlistSoundList;

    @FunctionalInterface
    public interface SaveAction {
        void save(List<Identifier> playlist) throws Exception;
    }

    public CPlaylistEditorScreen(Screen parent) {
        this(parent, "playlist", List.of(), playlist -> {
        });
    }

    public CPlaylistEditorScreen(Screen parent, String playlistName, List<Identifier> initialPlaylist, SaveAction saveAction) {
        this(parent, playlistName, initialPlaylist, saveAction, () -> {
        });
    }

    public CPlaylistEditorScreen(Screen parent, String playlistName, List<Identifier> initialPlaylist, SaveAction saveAction, Runnable onSavedSuccess) {
        this(parent, playlistName, initialPlaylist, saveAction, onSavedSuccess,
            NewcustommusicclientsideplayerClient.getModConfig().defaultTrackSource());
    }

    public CPlaylistEditorScreen(Screen parent, String playlistName, List<Identifier> initialPlaylist, SaveAction saveAction, Runnable onSavedSuccess, CTrackSourceType sourceType) {
        super(Component.translatable("screen.custommusicclientsideplayer.playlist_editor.title"));
        this.sourceType = sourceType;
        this.parent = parent;
        this.playlistName = playlistName;
        this.saveAction = saveAction;
        this.onSavedSuccess = onSavedSuccess;
        this.playlist.addAll(initialPlaylist);
        this.initialPlaylistSnapshot = List.copyOf(initialPlaylist);
    }

    @Override
    protected void init() {
        this.dropdownCoordinator.resetForRebuild();
        this.layout.removeChildren();
        this.layout.setHeaderHeight(36);
        LinearLayout header = this.layout.addToHeader(LinearLayout.vertical().spacing(4));
        header.defaultCellSetting().alignHorizontallyCenter();
        header.addChild(new StringWidget(this.getTitle(), this.font));
        this.searchBox = header.addChild(new EditBox(this.font, 0, 0, LIST_WIDTH, 15, Component.empty()));
        this.searchBox.setHint(SEARCH_HINT);
        this.searchBox.setValue(this.searchQuery);
        this.searchBox.setResponder(value -> {
            this.searchQuery = value;
            this.refreshVisibleLists();
        });

        this.availableSoundList = this.layout.addToContents(
            new IdentifierSelectionList(this.minecraft, this, LIST_WIDTH, this.height - 66, AVAILABLE_TITLE, ListRole.AVAILABLE_TRACKS)
        );
        this.playlistSoundList = this.layout.addToContents(
            new IdentifierSelectionList(this.minecraft, this, LIST_WIDTH, this.height - 66,
                Component.translatable("screen.custommusicclientsideplayer.playlist_editor.playlist_header", this.playlistName),
                ListRole.PLAYLIST_TRACKS)
        );

        LinearLayout footer = this.layout.addToFooter(LinearLayout.horizontal().spacing(8));
        this.namespaceSelector = footer.addChild(
            this.dropdownCoordinator.register(
                new CDropdownSelector<>(
                    0,
                    0,
                    NAMESPACE_SELECTOR_WIDTH,
                    NAMESPACE_SELECTOR_HEIGHT,
                    this.namespaces,
                    this.getCurrentNamespace(),
                    Component::literal,
                    this::selectNamespace,
                    ExpansionDirection.UP,
                    NAMESPACE_SELECTOR_HEIGHT,
                    MAX_VISIBLE_NAMESPACES
                )
            )
        );
        this.renamePlaylistButton = footer.addChild(Button.builder(Component.translatable("screen.custommusicclientsideplayer.rename_playlist.title"), button -> this.openRenameScreen()).width(130).build());
        this.doneButton = footer.addChild(Button.builder(CommonComponents.GUI_DONE, button -> this.onDoneClicked()).build());
        this.updateSaveButtons();

        this.layout.visitWidgets(guiEventListener -> this.addRenderableWidget(guiEventListener));

        this.repositionElements();
        this.reloadLists();
    }

    @Override
    protected void setInitialFocus() {
        if (this.searchBox != null) {
            this.setInitialFocus(this.searchBox);
        } else {
            super.setInitialFocus();
        }
    }

    @Override
    protected void repositionElements() {
        this.layout.arrangeElements();
        int contentHeight = this.layout.getContentHeight();
        int headerHeight = this.layout.getHeaderHeight();

        if (this.availableSoundList != null) {
            this.availableSoundList.updateSizeAndPosition(LIST_WIDTH, contentHeight, this.width / 2 - 15 - LIST_WIDTH, headerHeight);
        }

        if (this.playlistSoundList != null) {
            this.playlistSoundList.updateSizeAndPosition(LIST_WIDTH, contentHeight, this.width / 2 + 15, headerHeight);
        }

    }

    @Override
    public void onClose() {
        if (this.saveInProgress) {
            return;
        }
        this.dropdownCoordinator.closeAll();
        this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
        int mouseX = guiGraphics.mouseX();
        int mouseY = guiGraphics.mouseY();
        if (this.sourceType == CTrackSourceType.OGG_RESOURCE
            && this.catalogResources != CTrackSourcePresentation.resources(this.minecraft, this.sourceType)) {
            this.reloadLists();
        }
        boolean mouseCoveredByDropdown =
            this.dropdownCoordinator.isMouseOverExpandedOverlay(mouseX, mouseY);
        if (mouseCoveredByDropdown) {
            guiGraphics.extractWithoutMouse(() -> super.extractRenderState(guiGraphics));
        } else {
            super.extractRenderState(guiGraphics);
        }
        CTrackSourcePresentation.header(guiGraphics, this.minecraft, this.sourceType);
        this.dropdownCoordinator.extractOverlays(guiGraphics);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return this.dropdownCoordinator.mouseClicked(
            event,
            doubleClick,
            this::clearFocus
        )
            || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return this.dropdownCoordinator.mouseReleased(event)
            || super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(
        MouseButtonEvent event,
        double dragX,
        double dragY
    ) {
        return this.dropdownCoordinator.mouseDragged(event, dragX, dragY)
            || super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(
        double mouseX,
        double mouseY,
        double horizontalAmount,
        double verticalAmount
    ) {
        return this.dropdownCoordinator.mouseScrolled(
            mouseX,
            mouseY,
            horizontalAmount,
            verticalAmount
        ) || super.mouseScrolled(
            mouseX,
            mouseY,
            horizontalAmount,
            verticalAmount
        );
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return this.dropdownCoordinator.keyPressed(event)
            || super.keyPressed(event);
    }

    @Override
    public void removed() {
        this.dropdownCoordinator.closeAll();
        super.removed();
    }

    private void onDoneClicked() {
        if (this.minecraft == null || this.minecraft.gui.screen() != this || this.saveInProgress) {
            return;
        }

        if (!this.hasPlaylistChanged()) {
            this.onClose();
            return;
        }

        this.submitSave(this, this.saveAction, "screen.custommusicclientsideplayer.error.save_playlist_failed");
    }

    private boolean hasPlaylistChanged() {
        return !this.playlist.equals(this.initialPlaylistSnapshot);
    }

    private void openRenameScreen() {
        if (this.minecraft == null || this.minecraft.gui.screen() != this || this.saveInProgress) {
            return;
        }

        this.minecraft.gui.setScreen(new CRenamePlaylistScreen(this, this.playlistName, this::onRenameConfirmed, this.sourceType));
    }

    private void onRenameConfirmed(String newPlaylistName) {
        if (!(this.minecraft.gui.screen() instanceof CRenamePlaylistScreen renameScreen) || this.saveInProgress) {
            return;
        }

        this.submitSave(renameScreen, tracks -> CPlaylistRepository.renamePlaylist(
            this.playlistName, newPlaylistName, new CPlaylistData(this.sourceType, tracks, System.currentTimeMillis())
        ), "screen.custommusicclientsideplayer.error.rename_playlist_failed");
    }

    private void updateSaveButtons() {
        this.doneButton.active = !this.saveInProgress;
        this.renamePlaylistButton.active = !this.saveInProgress;
    }

    private void setSaving(Screen owner, boolean saving) {
        this.saveInProgress = saving;
        this.updateSaveButtons();
        if (owner instanceof CRenamePlaylistScreen renameScreen) {
            renameScreen.setSaving(saving);
        }
    }

    private void submitSave(Screen owner, SaveAction action, String failureKey) {
        List<Identifier> snapshot = List.copyOf(this.playlist);
        this.setSaving(owner, true);
        CompletableFuture.runAsync(() -> {
            try {
                action.save(snapshot);
            } catch (Exception exception) {
                throw new CompletionException(exception);
            }
        }).whenCompleteAsync((unused, failure) -> {
            this.setSaving(owner, false);
            if (this.minecraft.gui.screen() != owner) {
                return;
            }

            if (failure != null) {
                Component message = Component.translatable(failureKey);
                if (this.minecraft.player != null) {
                    this.minecraft.player.sendSystemMessage(message);
                } else {
                    CNotificationToast.show(this.minecraft, CNotificationToast.Kind.FAILURE, message, Component.empty());
                }
                return;
            }

            this.onSavedSuccess.run();
            if (this.minecraft.gui.screen() == owner) {
                this.minecraft.gui.setScreen(this.parent);
            }
        }, this.minecraft);
    }

    private void reloadLists() {
        if (this.availableSoundList == null || this.playlistSoundList == null) {
            return;
        }

        Collection<Identifier> all = CTrackSourcePresentation.resources(this.minecraft, this.sourceType);
        this.catalogResources = all;
        this.allTracks = all.stream()
            .sorted(CTrackSourcePresentation.order(this.sourceType))
            .toList();
        String previousNamespace = this.getCurrentNamespace();
        List<String> availableNamespaces = this.allTracks.stream()
            .map(Identifier::getNamespace)
            .distinct()
            .sorted()
            .toList();
        this.namespaces = availableNamespaces.isEmpty()
            ? List.of("minecraft")
            : availableNamespaces;
        int previousIndex = this.namespaces.indexOf(previousNamespace);
        this.namespaceIndex = previousIndex >= 0 ? previousIndex : 0;
        if (this.namespaceSelector != null) {
            this.namespaceSelector.replaceOptions(this.namespaces);
            this.namespaceSelector.selectValue(this.getCurrentNamespace());
        }

        this.refreshAvailableList();
        this.refreshPlaylistList();
    }

    private void refreshVisibleLists() {
        this.refreshAvailableList();
        this.refreshPlaylistList();
    }

    private void refreshAvailableList() {
        if (this.availableSoundList == null || this.playlistSoundList == null) {
            return;
        }

        String namespace = this.getCurrentNamespace();
        this.availableSoundList.setTitle(Component.translatable("screen.custommusicclientsideplayer.playlist_editor.available_sounds_with_namespace", namespace));
        this.searchPattern = CTrackSourcePresentation.searchPattern(this.searchQuery);
        List<Identifier> available = this.allTracks.stream()
            .filter(id -> !this.playlist.contains(id))
            .filter(id -> id.getNamespace().equals(namespace))
            .filter(id -> CTrackSourcePresentation.matches(this.searchPattern, id.getPath())
                || CTrackSourcePresentation.matches(this.searchPattern, CTrackNameRepository.getDisplayName(this.sourceType, id)))
            .toList();
        this.availableSoundList.setIdentifiers(available);
    }

    private void refreshPlaylistList() {
        if (this.playlistSoundList == null) {
            return;
        }

        this.playlistSoundList.setIdentifiers(List.copyOf(this.playlist));
    }

    private String getCurrentNamespace() {
        if (this.namespaces.isEmpty()) {
            return "minecraft";
        }

        if (this.namespaceIndex < 0 || this.namespaceIndex >= this.namespaces.size()) {
            this.namespaceIndex = 0;
        }

        return this.namespaces.get(this.namespaceIndex);
    }

    private void selectNamespace(String namespace) {
        int selectedIndex = this.namespaces.indexOf(namespace);
        if (selectedIndex < 0 || selectedIndex == this.namespaceIndex) {
            return;
        }

        this.namespaceIndex = selectedIndex;
        this.refreshAvailableList();
    }

    private void addToPlaylist(Identifier id) {
        if (!this.playlist.contains(id)) {
            this.playlist.add(id);
            this.refreshAvailableList();
            this.refreshPlaylistList();
        }
    }

    private void removeFromPlaylist(Identifier id) {
        if (this.playlist.remove(id)) {
            this.refreshAvailableList();
            this.refreshPlaylistList();
        }
    }

    private void moveUp(Identifier id) {
        int index = this.playlist.indexOf(id);
        if (index > 0) {
            Identifier prev = this.playlist.get(index - 1);
            this.playlist.set(index - 1, id);
            this.playlist.set(index, prev);
            this.refreshPlaylistList();
        }
    }

    private void moveDown(Identifier id) {
        int index = this.playlist.indexOf(id);
        if (index >= 0 && index < this.playlist.size() - 1) {
            Identifier next = this.playlist.get(index + 1);
            this.playlist.set(index + 1, id);
            this.playlist.set(index, next);
            this.refreshPlaylistList();
        }
    }

    private void playUiClickSound() {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        }
    }

    private boolean canMoveUp(Identifier id) {
        return this.playlist.indexOf(id) > 0;
    }

    private boolean canMoveDown(Identifier id) {
        int idx = this.playlist.indexOf(id);
        return idx >= 0 && idx < this.playlist.size() - 1;
    }

    private String getDisplayName(Identifier id) {
        return CTrackNameRepository.getDisplayName(this.sourceType, id);
    }

    private enum ListRole {
        AVAILABLE_TRACKS,
        PLAYLIST_TRACKS
    }

    private static final class IdentifierSelectionList extends ObjectSelectionList<IdentifierSelectionList.Entry> {
        private final Font font;
        private final CPlaylistEditorScreen screen;
        private Component title;
        private final ListRole listRole;

        private IdentifierSelectionList(Minecraft minecraft, CPlaylistEditorScreen screen, int width, int height, Component title, ListRole listRole) {
            super(minecraft, width, height, 33, 36);
            this.font = minecraft.font;
            this.screen = screen;
            this.title = title;
            this.listRole = listRole;
            this.centerListVertically = false;
        }

        void setTitle(Component title) {
            this.title = title;
        }

        @Override
        public int getRowWidth() {
            return this.width - 4;
        }

        @Override
        protected int scrollBarX() {
            return this.getRight() - 6;
        }

        void setIdentifiers(List<Identifier> identifiers) {
            this.clearEntries();
            this.addEntry(new HeaderEntry(this.font, this.title), 14);

            if (identifiers.isEmpty()) {
                this.addEntry(new PlaceholderEntry(this.font, Component.translatable("screen.custommusicclientsideplayer.playlist_editor.empty")));
            } else {
                for (Identifier id : identifiers) {
                    this.addEntry(new SoundEntry(this.font, this, id));
                }
            }

            this.refreshScrollAmount();
            this.setSelected(null);
        }

        private abstract static class Entry extends ObjectSelectionList.Entry<Entry> {
        }

        private static final class HeaderEntry extends Entry {
            private static final int HORIZONTAL_PADDING = 4;

            private final Font font;
            private final Component text;

            private HeaderEntry(Font font, Component text) {
                this.font = font;
                this.text = text;
            }

            /**
             * Clips only the visual title to this list's content width. The
             * original component remains unchanged for both the tooltip and
             * narration, while the tooltip hit box follows the exact bounds of
             * the centered text that is actually visible.
             */
            @Override
            public void extractContent(GuiGraphicsExtractor guiGraphics, boolean hovered) {
                int mouseX = guiGraphics.mouseX();
                int mouseY = guiGraphics.mouseY();
                int textAreaLeft = this.getContentX() + HORIZONTAL_PADDING;
                int textAreaRight = Math.max(
                    textAreaLeft,
                    this.getContentRight() - HORIZONTAL_PADDING
                );
                int availableWidth = textAreaRight - textAreaLeft;
                boolean clipped = this.font.width(this.text) > availableWidth;
                net.minecraft.util.FormattedCharSequence visibleText = clipped
                    ? net.minecraft.client.gui.components.ComponentRenderUtils.clipText(
                        this.text,
                        this.font,
                        availableWidth
                    )
                    : this.text.getVisualOrderText();
                int visibleWidth = this.font.width(visibleText);
                int textX = textAreaLeft + (availableWidth - visibleWidth) / 2;
                int textY = this.getContentYMiddle() - this.font.lineHeight / 2;

                guiGraphics.text(
                    this.font,
                    visibleText,
                    textX,
                    textY,
                    COLOR_TEXT_WHITE,
                    false
                );
                if (clipped
                        && mouseX >= textX
                        && mouseX < textX + visibleWidth
                        && mouseY >= textY
                        && mouseY < textY + this.font.lineHeight) {
                    guiGraphics.setTooltipForNextFrame(this.text, mouseX, mouseY);
                }
            }

            @Override
            public Component getNarration() {
                return this.text;
            }
        }

        private static final class PlaceholderEntry extends Entry {
            private final Font font;
            private final Component text;

            private PlaceholderEntry(Font font, Component text) {
                this.font = font;
                this.text = text;
            }

            @Override
            public void extractContent(GuiGraphicsExtractor guiGraphics, boolean hovered) {
                guiGraphics.centeredText(this.font, this.text, this.getX() + this.getWidth() / 2, this.getContentYMiddle() - this.font.lineHeight / 2, COLOR_TEXT_GRAY);
            }

            @Override
            public Component getNarration() {
                return this.text;
            }
        }

        private static final class SoundEntry extends Entry implements SelectableEntry {
            private final Font font;
            private final IdentifierSelectionList list;
            private final Identifier id;

            private SoundEntry(Font font, IdentifierSelectionList list, Identifier id) {
                this.font = font;
                this.list = list;
                this.id = id;
            }

            @Override
            public void extractContent(GuiGraphicsExtractor guiGraphics, boolean hovered) {
                int mouseX = guiGraphics.mouseX();
                int mouseY = guiGraphics.mouseY();
                String fileName = this.list.screen.getDisplayName(this.id);
                boolean missingNamespace = this.list.listRole == ListRole.PLAYLIST_TRACKS
                    && this.list.screen.namespaces.stream().noneMatch(namespace -> namespace.equals(this.id.getNamespace()));
                boolean unplayableTrack = this.list.listRole == ListRole.PLAYLIST_TRACKS
                    && !CPlaybackController.isTrackPlayable(this.list.minecraft, this.id, this.list.screen.sourceType);
                if (missingNamespace || unplayableTrack) {
                    guiGraphics.fill(this.getContentX() - 1, this.getContentY() - 1, this.getContentRight() + 1, this.getContentBottom() + 1, COLOR_INCOMPATIBLE_ROW);
                }

                Identifier icon = this.id.getNamespace().equals("minecraft") ? MC_MUS_ICON : OTHER_MUS_ICON;
                guiGraphics.blit(GuiPipeline.TEXTURED, icon, this.getContentX(), this.getContentY(), 0.0F, 0.0F, 32, 32, 32, 32);

                int textX = this.getContentX() + 34;
                boolean nameTooltip = CListNameRenderer.extract(guiGraphics, this.font,
                    CTrackSourcePresentation.highlight(fileName,
                        this.list.listRole == ListRole.AVAILABLE_TRACKS ? this.list.screen.searchPattern : null),
                    CTrackSourcePresentation.nameColor(this.list.screen.sourceType, this.id),
                    textX, this.getContentY() + 1, this.getContentRight(), this.list,
                    this.list.scrollBarX(), mouseX, mouseY);
                guiGraphics.text(this.font, CTrackSourcePresentation.description(this.list.screen.sourceType, this.id), textX, this.getContentY() + 12, COLOR_TEXT_GRAY, false);

                if (hovered && !nameTooltip) {
                    if (missingNamespace) {
                        guiGraphics.setTooltipForNextFrame(UNKNOWN_NAMESPACE_TOOLTIP, mouseX, mouseY);
                    } else if (unplayableTrack) {
                        guiGraphics.setTooltipForNextFrame(UNPLAYABLE_TRACK_TOOLTIP, mouseX, mouseY);
                    }
                }

                boolean showHoverOverlay = !this.list.minecraft.getLastInputType().isMouse() || hovered || this.list.getSelected() == this && this.list.isFocused();
                if (showHoverOverlay && !this.list.screen.saveInProgress) {
                    guiGraphics.fill(this.getContentX(), this.getContentY(), this.getContentX() + 32, this.getContentY() + 32, -1601138544);
                    int localX = mouseX - this.getContentX();
                    int localY = mouseY - this.getContentY();

                    if (this.list.listRole == ListRole.AVAILABLE_TRACKS) {
                        if (mouseOverIcon(localX, localY, 32)) {
                            guiGraphics.blitSprite(GuiPipeline.TEXTURED, SELECT_HIGHLIGHTED_SPRITE, this.getContentX(), this.getContentY(), 32, 32);
                        } else {
                            guiGraphics.blitSprite(GuiPipeline.TEXTURED, SELECT_SPRITE, this.getContentX(), this.getContentY(), 32, 32);
                        }
                    } else {
                        if (mouseOverLeftHalf(localX, localY, 32)) {
                            guiGraphics.blitSprite(GuiPipeline.TEXTURED, UNSELECT_HIGHLIGHTED_SPRITE, this.getContentX(), this.getContentY(), 32, 32);
                        } else {
                            guiGraphics.blitSprite(GuiPipeline.TEXTURED, UNSELECT_SPRITE, this.getContentX(), this.getContentY(), 32, 32);
                        }

                        if (this.list.screen.canMoveUp(this.id)) {
                            if (mouseOverTopRightQuarter(localX, localY, 32)) {
                                guiGraphics.blitSprite(GuiPipeline.TEXTURED, MOVE_UP_HIGHLIGHTED_SPRITE, this.getContentX(), this.getContentY(), 32, 32);
                            } else {
                                guiGraphics.blitSprite(GuiPipeline.TEXTURED, MOVE_UP_SPRITE, this.getContentX(), this.getContentY(), 32, 32);
                            }
                        }

                        if (this.list.screen.canMoveDown(this.id)) {
                            if (mouseOverBottomRightQuarter(localX, localY, 32)) {
                                guiGraphics.blitSprite(GuiPipeline.TEXTURED, MOVE_DOWN_HIGHLIGHTED_SPRITE, this.getContentX(), this.getContentY(), 32, 32);
                            } else {
                                guiGraphics.blitSprite(GuiPipeline.TEXTURED, MOVE_DOWN_SPRITE, this.getContentX(), this.getContentY(), 32, 32);
                            }
                        }
                    }
                }
            }

            @Override
            public Component getNarration() {
                return Component.literal(this.id.toString());
            }

            @Override
            public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
                if (this.list.screen.saveInProgress) {
                    return true;
                }
                int localX = (int)event.x() - this.getContentX();
                int localY = (int)event.y() - this.getContentY();

                if (this.list.listRole == ListRole.AVAILABLE_TRACKS) {
                    if (mouseOverIcon(localX, localY, 32)) {
                        this.list.screen.playUiClickSound();
                        this.list.screen.addToPlaylist(this.id);
                        return true;
                    }
                } else {
                    if (mouseOverLeftHalf(localX, localY, 32)) {
                        this.list.screen.playUiClickSound();
                        this.list.screen.removeFromPlaylist(this.id);
                        return true;
                    }

                    if (this.list.screen.canMoveUp(this.id) && mouseOverTopRightQuarter(localX, localY, 32)) {
                        this.list.screen.playUiClickSound();
                        this.list.screen.moveUp(this.id);
                        return true;
                    }

                    if (this.list.screen.canMoveDown(this.id) && mouseOverBottomRightQuarter(localX, localY, 32)) {
                        this.list.screen.playUiClickSound();
                        this.list.screen.moveDown(this.id);
                        return true;
                    }
                }

                return super.mouseClicked(event, doubleClick);
            }
        }
    }
}
