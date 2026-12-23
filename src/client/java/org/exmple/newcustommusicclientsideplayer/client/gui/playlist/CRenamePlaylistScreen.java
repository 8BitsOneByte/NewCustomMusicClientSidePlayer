package org.exmple.newcustommusicclientsideplayer.client.gui.playlist;

import java.io.IOException;
import java.util.Objects;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.exmple.newcustommusicclientsideplayer.client.gui.track.CTrackSourcePresentation;
import org.exmple.newcustommusicclientsideplayer.client.storage.CPlaylistRepository;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import org.exmple.newcustommusicclientsideplayer.client.storage.CTrackSourceType;
import org.exmple.newcustommusicclientsideplayer.client.bootstrap.NewcustommusicclientsideplayerClient;

@NullMarked
public final class CRenamePlaylistScreen extends Screen {
    private static final int MAX_PLAYLIST_NAME_LENGTH = 50;
    private static final int INPUT_MAX_LENGTH = 60;
    private static final int INPUT_BOX_WIDTH = 260;
    private static final Component TITLE = Component.translatable("screen.custommusicclientsideplayer.rename_playlist.title");
    private static final Component NAME_LABEL = Component.translatable("screen.custommusicclientsideplayer.playlist_name");
    private static final Component SAME_AS_ORIGINAL_ERROR = Component.translatable("screen.custommusicclientsideplayer.error.rename_same_as_original");
    private static final Component EMPTY_NAME_ERROR = Component.translatable("screen.custommusicclientsideplayer.error.playlist_name_empty");
    private static final Component DUPLICATE_NAME_ERROR = Component.translatable("screen.custommusicclientsideplayer.error.playlist_name_duplicate");
    private static final Component TOO_LONG_NAME_ERROR = Component.translatable("screen.custommusicclientsideplayer.error.playlist_name_too_long");
    private static final Component NAME_HINT = Component.translatable("screen.custommusicclientsideplayer.playlist_name_hint");

    private final CTrackSourceType sourceType;
    private final Screen parent;
    private final String originalName;
    private final Consumer<String> onRename;
    private final Set<String> existingNames = new HashSet<>();

    @Nullable
    private EditBox nameEdit;
    @Nullable
    private Button renameButton;
    @Nullable
    private Button cancelButton;
    private boolean saving;

    public CRenamePlaylistScreen(Screen parent, String originalName, Consumer<String> onRename) {
        this(parent, originalName, onRename, NewcustommusicclientsideplayerClient.getModConfig().defaultTrackSource());
    }

    public CRenamePlaylistScreen(Screen parent, String originalName, Consumer<String> onRename, CTrackSourceType sourceType) {
        super(TITLE);
        this.sourceType = sourceType;
        this.parent = parent;
        this.originalName = originalName;
        this.onRename = onRename;
    }

    @Override
    protected void init() {
        String draftName = this.nameEdit == null ? this.originalName : this.nameEdit.getValue();
        this.loadExistingNames();

        EditBox nameEdit = new EditBox(this.font, this.width / 2 - INPUT_BOX_WIDTH / 2, 160, INPUT_BOX_WIDTH, 20, NAME_LABEL);
        nameEdit.setMaxLength(INPUT_MAX_LENGTH);
        nameEdit.setHint(NAME_HINT);
        nameEdit.setValue(draftName);
        nameEdit.setResponder(ignoredName -> this.updateValidationState());
        this.nameEdit = nameEdit;
        this.addRenderableWidget(nameEdit);

        this.renameButton = this.addRenderableWidget(
            Button.builder(Component.translatable("screen.custommusicclientsideplayer.rename_playlist.rename_button"), ignoredButton -> this.renamePlaylist())
                .bounds(this.width / 2 - 155, this.height - 28, 150, 20)
                .build()
        );

        this.cancelButton = this.addRenderableWidget(
            Button.builder(CommonComponents.GUI_CANCEL, ignoredButton -> this.onClose())
                .bounds(this.width / 2 + 5, this.height - 28, 150, 20)
                .build()
        );

        this.setSaving(this.saving);
    }

    void setSaving(boolean saving) {
        this.saving = saving;
        Objects.requireNonNull(this.nameEdit).setEditable(!saving);
        Objects.requireNonNull(this.cancelButton).active = !saving;
        this.updateValidationState();
    }

    @Override
    public void onClose() {
        if (!this.saving) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
        super.extractRenderState(guiGraphics);
        CTrackSourcePresentation.header(guiGraphics, this.minecraft, this.sourceType);
        guiGraphics.centeredText(this.font, this.title, this.width / 2, 50, -1);
        guiGraphics.centeredText(this.font, NAME_LABEL, this.width / 2, 142, -1);
    }

    private void loadExistingNames() {
        this.existingNames.clear();
        try {
            List<String> names = CPlaylistRepository.listPlaylistNames(this.sourceType);
            this.existingNames.addAll(names);
        } catch (IOException ignored) {
        }
    }

    private void updateValidationState() {
        Component error = this.validateCurrentName();
        Button renameButton = Objects.requireNonNull(this.renameButton);
        renameButton.active = !this.saving && error == null;
        renameButton.setTooltip(error == null ? null : Tooltip.create(error));
    }

    @Nullable
    private Component validateCurrentName() {
        EditBox nameEdit = Objects.requireNonNull(this.nameEdit);
        String candidate = nameEdit.getValue().trim();
        if (candidate.equals(this.originalName)) {
            return SAME_AS_ORIGINAL_ERROR;
        }

        if (candidate.isEmpty()) {
            return EMPTY_NAME_ERROR;
        }

        if (this.existingNames.contains(candidate)) {
            return DUPLICATE_NAME_ERROR;
        }

        if (candidate.length() > MAX_PLAYLIST_NAME_LENGTH) {
            return TOO_LONG_NAME_ERROR;
        }

        return null;
    }

    private void renamePlaylist() {
        if (this.saving || this.minecraft.gui.screen() != this) {
            return;
        }
        Component error = this.validateCurrentName();
        if (error != null) {
            this.updateValidationState();
            return;
        }

        this.onRename.accept(Objects.requireNonNull(this.nameEdit).getValue().trim());
    }
}
