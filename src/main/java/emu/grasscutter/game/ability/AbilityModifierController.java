package emu.grasscutter.game.ability;

import emu.grasscutter.data.common.AbilityMath;
import emu.grasscutter.game.entity.EntityTeam;
import emu.grasscutter.game.entity.EntityVehicle;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.managers.climate.ClimateManager;
import lombok.Getter;
import lombok.val;
import teyvat.ability.config.ConfigAbilityModifier;
import teyvat.ability.config.enums.AbilityState;
import teyvat.ability.config.mixins.InfinitePhlogistonMixin;
import teyvat.ability.config.mixins.ResistClimateMixin;

import java.util.HashMap;
import java.util.Map;

public class AbilityModifierController {

    @Getter private final Ability ability;
    @Getter private final ConfigAbilityModifier modifierData;
    private final Map<String, Integer> abilityPropertyIdxMap = new HashMap<>();

    public AbilityModifierController(Ability ability, ConfigAbilityModifier modifierData) {
        this.ability = ability;
        this.modifierData = modifierData;
    }

    public void attach(GameEntity<?> entity) {
        for (var prop: modifierData.getProperties().entrySet()) {
            int idx = entity.addAbilityProperty(prop.getKey(), AbilityMath.evaluate(prop.getValue(), ability));
            abilityPropertyIdxMap.put(prop.getKey(), idx);
        }

        var resistClimates = modifierData.getMixins().stream()
            .filter(ResistClimateMixin.class::isInstance).map(ResistClimateMixin.class::cast).toList();
        if (!resistClimates.isEmpty()) {
            var player = ClimateManager.getAffectedPlayer(entity);
            if (player != null) {
                player.getClimateManager().addResists(this, entity, resistClimates, ability);
            } else {
                AbilityManager.getLogger().warn("ResistClimateMixin on {} isn't on an avatar nor a team, at {}", entity, ability.getName());
            }
        }

        Ability.addOnKillMixins(entity, this, modifierData.getMixins(), ability);

        // e.g. on the team in Natlan's phlogiston particle areas, or on a vehicle (SceneObj_SPVehicle_InfinitePhlogiston)
        if (modifierData.getMixins().stream().anyMatch(InfinitePhlogistonMixin.class::isInstance)) {
            entity.addInfinitePhlogiston(this);
            // Observed: an indwelled saurian's phlogiston is restored to full. Unknown for the team's (the SGV), left as is.
            // Likely the modifier is on the team, restoring the vehicles its player is in
            if (entity instanceof EntityVehicle vehicle) {
                vehicle.restorePhlogiston();
            } else if (entity instanceof EntityTeam team && team.getPlayer() != null) {
                val player = team.getPlayer();
                player.getScene().getVehiclesOf(player).forEach(EntityVehicle::restorePhlogiston);
            }
        }

        val state = modifierData.getState();
        if (state != null && state != AbilityState.None) entity.addAbilityState(this, state);
    }

    public void detach(GameEntity<?> entity) {
        for (var prop: modifierData.getProperties().entrySet()) {
            entity.removeAbilityProperty(prop.getKey(), abilityPropertyIdxMap.get(prop.getKey()));
        }

        var player = ClimateManager.getAffectedPlayer(entity);
        if (player != null) player.getClimateManager().removeResists(this);

        entity.removeOnKillEvent(this);
        entity.removeInfinitePhlogiston(this);
        entity.removeAbilityState(this);
    }
}
