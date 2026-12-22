package emu.grasscutter.data.binout.config.fields;

import lombok.AccessLevel;
import lombok.Data;
import lombok.experimental.FieldDefaults;

@Data
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ConfigCombatProperty {
    float HP;
    boolean isLockHP;
    boolean isInvincible;
    boolean isGhostToAllied;
    float attack;
    float defence;
    float weight;
    boolean useCreatorProperty;

    /** Whether nothing is set, as in the blocks some exports fill in for a config without one */
    public boolean isUnset() {
        return HP == 0 && attack == 0 && defence == 0
            && !isLockHP && !isInvincible && !isGhostToAllied && !useCreatorProperty;
    }
}
