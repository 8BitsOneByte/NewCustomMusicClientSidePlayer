package org.exmple.newcustommusicclientsideplayer.client.config;

import java.util.Objects;
import org.exmple.newcustommusicclientsideplayer.client.storage.CTrackSourceType;

public final class CModConfigEditSession {
    private CModConfig applied;
    private CModConfig draft;

    public CModConfigEditSession(CModConfig applied) {
        this.applied = Objects.requireNonNull(applied, "applied");
        this.draft = applied;
    }

    public CModConfig applied() {
        return this.applied;
    }

    public CModConfig draft() {
        return this.draft;
    }

    public void acceptMenuShortcutSettings(CModConfig current) {
        if (this.draft.useModHotkeysInMenu() == this.applied.useModHotkeysInMenu()) {
            this.draft = this.draft.withUseModHotkeysInMenu(current.useModHotkeysInMenu());
        }
        if (this.draft.playbackVolumePercent() == this.applied.playbackVolumePercent()) {
            this.draft = this.draft.withPlaybackVolumePercent(current.playbackVolumePercent());
        }
        this.applied = this.applied.withUseModHotkeysInMenu(current.useModHotkeysInMenu())
            .withPlaybackVolumePercent(current.playbackVolumePercent());
    }

    public boolean isDirty() {
        return !this.draft.equals(this.applied);
    }

    public void setKeepPlayingInGameMenu(boolean enabled) {
        this.draft = this.draft.withKeepPlayingInGameMenu(enabled);
    }

    public void setUseModHotkeysInMenu(boolean enabled) {
        this.draft = this.draft.withUseModHotkeysInMenu(enabled);
    }

    public void setCheckForUpdates(boolean enabled) {
        this.draft = this.draft.withCheckForUpdates(enabled);
    }

    public void setNowPlayingToastMode(CNowPlayingToastMode mode) {
        this.draft = this.draft.withNowPlayingToastMode(mode);
    }

    public void setNowPlayingFeedbackMode(CNowPlayingFeedbackMode mode) {
        this.draft = this.draft.withNowPlayingFeedbackMode(mode);
    }

    public void setDefaultTrackSource(CTrackSourceType sourceType) {
        this.draft = this.draft.withDefaultTrackSource(sourceType);
    }

    public void setPlaybackVolumePercent(int playbackVolumePercent) {
        this.draft = this.draft.withPlaybackVolumePercent(playbackVolumePercent);
    }

    /**
     * Replaces only the editable draft. Import flows use this to preview imported values without
     * changing the clean applied baseline or saving to disk.
     */
    public void replaceDraft(CModConfig draft) {
        this.draft = Objects.requireNonNull(draft, "draft");
    }

    public void resetDraftToDefaults() {
        this.replaceDraft(CModConfig.defaults());
    }

    /**
     * Promotes the current draft to the clean applied baseline. This method does not persist the
     * configuration or change runtime services; callers must perform those operations successfully
     * before committing the draft so a failed Apply leaves the session dirty.
     */
    public void applyDraft() {
        this.applied = this.draft;
    }

    /**
     * Discards only changes made since the most recent successful Apply. Because Apply replaces the
     * baseline, a later Back or Esc restores that latest applied value rather than the value that was
     * loaded when the session was originally opened.
     */
    public void discardDraft() {
        this.draft = this.applied;
    }
}
