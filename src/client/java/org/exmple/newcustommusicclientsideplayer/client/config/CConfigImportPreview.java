package org.exmple.newcustommusicclientsideplayer.client.config;

import java.util.List;
import java.util.Objects;

public final class CConfigImportPreview {
    private final CModConfig compatibleConfig;
    private final boolean hasCompatibleChanges;
    private final List<String> skippedFields;
    private final boolean importsMenuHotkeys;
    private final boolean importsVolume;

    CConfigImportPreview(CModConfig compatibleConfig, boolean hasCompatibleChanges, List<String> skippedFields,
                         boolean importsMenuHotkeys, boolean importsVolume) {
        this.importsMenuHotkeys = importsMenuHotkeys;
        this.importsVolume = importsVolume;
        this.compatibleConfig = Objects.requireNonNull(compatibleConfig, "compatibleConfig");
        this.hasCompatibleChanges = hasCompatibleChanges;
        this.skippedFields = List.copyOf(skippedFields);
    }

    public CModConfig compatibleConfig() {
        return this.compatibleConfig;
    }

    public CModConfig compatibleConfig(CModConfig latestDraft) {
        CModConfig result = this.compatibleConfig;
        if (!this.importsMenuHotkeys) {
            result = result.withUseModHotkeysInMenu(latestDraft.useModHotkeysInMenu());
        }
        if (!this.importsVolume) {
            result = result.withPlaybackVolumePercent(latestDraft.playbackVolumePercent());
        }
        return result;
    }

    public boolean hasCompatibleChanges() {
        return this.hasCompatibleChanges;
    }

    public boolean hasSkippedFields() {
        return !this.skippedFields.isEmpty();
    }

    public List<String> skippedFields() {
        return this.skippedFields;
    }
}
