package emu.grasscutter.data.binout.config;

import java.util.List;
import java.util.Map;

import emu.grasscutter.data.binout.config.fields.ConfigCombat;
import lombok.Data;

@Data
public class ConfigGlobalCombat {
    private DefaultAbilities defaultAbilities;
    /** Shared combat configs by name, e.g. {@code canBeLockOn}, see {@link ConfigEntityGadget} */
    private Map<String, ConfigCombat> combatTemplate;
    //TODO: Add more indices

    @Data
    public class DefaultAbilities {
        private String monterEliteAbilityName;
        private List<String> nonHumanoidMoveAbilities;
        private List<String> levelDefaultAbilities;
        private List<String> levelElementAbilities;
        private List<String> levelItemAbilities;
        private List<String> levelSBuffAbilities;
        private List<String> dungeonAbilities;  // absent in current data
        private List<String> defaultMPLevelAbilities;
        private List<String> defaultAvatarAbilities;
        private List<String> defaultTeamAbilities;
    }
}
