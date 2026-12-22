package emu.grasscutter.game.entity;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.binout.config.ConfigEntityGadget;
import emu.grasscutter.data.binout.config.fields.ConfigCombatProperty;
import emu.grasscutter.data.binout.config.fields.ConfigAbilityData;
import emu.grasscutter.data.excels.GadgetData;
import emu.grasscutter.game.ability.AbilityManager;
import emu.grasscutter.game.entity.create_config.CreateGadgetEntityConfig;
import emu.grasscutter.game.entity.gadget.content.GadgetContent;
import emu.grasscutter.game.entity.interfaces.ConfigAbilityDataAbilityEntity;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.FightProperty;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.server.event.entity.EntityDamageEvent;
import emu.grasscutter.server.packet.send.PacketGadgetStateNotify;
import emu.grasscutter.utils.Position;
import lombok.Getter;
import lombok.Setter;
import lombok.val;
import org.anime_game_servers.gi_lua.models.ScriptArgs;
import org.anime_game_servers.gi_lua.models.constants.EventType;
import org.anime_game_servers.multi_proto.gi.messages.gadget.GadgetInteractReq;
import org.anime_game_servers.multi_proto.gi.messages.scene.VisionType;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import static org.anime_game_servers.gi_lua.models.constants.EventType.EVENT_SPECIFIC_GADGET_HP_CHANGE;

public abstract class EntityBaseGadget extends GameEntity<CreateGadgetEntityConfig> implements ConfigAbilityDataAbilityEntity {
    @Getter protected final int gadgetId;

    @Getter private final Position bornPos;
    @Getter private final Position bornRot;
    @Getter(onMethod = @__(@Override))
    protected final Position position;
    @Getter(onMethod = @__(@Override))
    protected final Position rotation;

    @Getter private final int campId;
    @Getter private final int campType;
    @Getter private int state;
    @Getter private int ticksSinceStateChange;
    @Nullable @Getter private final GadgetData gadgetData;
    @Nullable @Getter private final ConfigEntityGadget configGadget;
    @Getter private final GadgetContent content;
    @Getter @Setter private boolean interactEnabled;
    @Getter private int interactId;
    @Getter @Setter private List<Integer> arguments;
    @Getter @Setter private Player owner;
//    @Getter @Setter private GameEntity<?> ownerEntity;
    @Getter @Setter private int ownerEntityId;
    /** The entity whose properties this gadget uses, see {@link #getPropOwnerEntity()} */
    @Getter private final int propOwnerEntityId;
    @Getter private final int targetEntityId;
    @Getter @Setter private List<GameEntity<?>> children = new ArrayList<>();

    public GameEntity<?> getOwnerEntity() {
        return getScene().getEntityById(ownerEntityId);
    }

    /** The prop owner from the current scene, null when there is none or it's missing from the scene */
    @Nullable
    public GameEntity<?> getPropOwnerEntity() {
        if (this.propOwnerEntityId == 0) return null;
        val entity = getScene().getEntityById(this.propOwnerEntityId);
        if (entity == null) {
            Grasscutter.getLogger().warn("Gadget {} ({}) prop owner entity {} is missing from the scene",
                this.gadgetId, getId(), this.propOwnerEntityId);
        }
        return entity;
    }

    protected EntityBaseGadget(Scene scene, CreateGadgetEntityConfig gadgetCreateConfig) {
        super(scene, gadgetCreateConfig);
        this.gadgetId = gadgetCreateConfig.getGadgetId();
        this.bornPos = gadgetCreateConfig.getBornPos();
        this.bornRot = gadgetCreateConfig.getBornRot();
        this.position = gadgetCreateConfig.getPos();
        this.rotation = gadgetCreateConfig.getRot();
        this.campId = gadgetCreateConfig.getCampId();
        this.campType = gadgetCreateConfig.getCampType();
        this.state = gadgetCreateConfig.getGadgetState();
        this.gadgetData = gadgetCreateConfig.getGadgetData();
        this.configGadget = gadgetCreateConfig.getConfigEntityGadget();
        this.interactEnabled = gadgetCreateConfig.isEnableInteract();
        this.interactId = gadgetCreateConfig.getInteractId();
        this.arguments = gadgetCreateConfig.getArguments();
        this.owner = gadgetCreateConfig.getPlayerOwner();
        if (gadgetCreateConfig.getOwner() != null) {
            this.ownerEntityId = gadgetCreateConfig.getOwner().getId();
        }
        this.propOwnerEntityId = gadgetCreateConfig.getPropOwnerEntityId();
        this.targetEntityId = gadgetCreateConfig.getTargetEntityId();

        if(gadgetCreateConfig.getContent() == null) {
            this.content = buildContent(gadgetCreateConfig);
        } else {
            this.content = gadgetCreateConfig.getContent();
        }

        if (this.configGadget != null
            && this.configGadget.getGlobalValue() != null
            && this.configGadget.getGlobalValue().getInitServerGlobalValues() != null) {
            this.getGlobalAbilityValues()
                .putAll(this.configGadget.getGlobalValue().getInitServerGlobalValues());
        }
        fillFightProps(configGadget);
        initAbilities();
    }

    public abstract GadgetContent buildContent(CreateGadgetEntityConfig config);

    @Override
    public int getEntityTypeId() {
        return getGadgetId();
    }

    @Override
    public void onDeath(int killerId) {
        super.onDeath(killerId); // Invoke super class's onDeath() method.

        getScene().getPlayers().forEach(p -> p.getQuestManager().queueEvent(QuestContent.QUEST_CONTENT_DESTROY_GADGET, this.getGadgetId()));
    }

    @Override
    public void onRemoved() {
        super.onRemoved();
        if(!children.isEmpty()) {
            getScene().removeEntities(children, VisionType.VISION_REMOVE);
            children.clear();
        }
    }

    @Override
    public void callLuaHPEvent(EntityDamageEvent event) {
        super.callLuaHPEvent(event);
        getScene().getScriptManager().callEvent(new ScriptArgs(this.getGroupId(), EVENT_SPECIFIC_GADGET_HP_CHANGE, getConfigId(), getGadgetId())
            .setSourceEntityId(getId())
            .setParam3((int) this.getFightProperty(FightProperty.FIGHT_PROP_CUR_HP))
            .setEventSource(getConfigId())
        );
    }

    /**
     * The combat property a gadget uses, null for a gadget without HP. As official, checked on v7.2 max HP only:
     * its template's, even over its own (gadgets 73213008, 73213009), else its own, else the "default" template's when it
     * has abilities, else none.
     */
    @Nullable
    private ConfigCombatProperty resolveCombatProperty(ConfigEntityGadget configGadget) {
        val templateName = configGadget.getCombatTemplate();
        if (templateName != null && !templateName.isEmpty()) {
            val template = getCombatTemplateProperty(templateName);
            if (template != null) return template;
            Grasscutter.getLogger().warn("Gadget {} uses unknown combat template {}", this.gadgetId, templateName);
        }

        val own = configGadget.getCombat() != null ? configGadget.getCombat().getProperty() : null;
        if (own != null && !own.isUnset()) return own;

        return configGadget.usesAbilities() ? getCombatTemplateProperty("default") : null;
    }

    @Nullable
    private static ConfigCombatProperty getCombatTemplateProperty(String name) {
        val globalCombat = GameData.getConfigGlobalCombat();
        if (globalCombat == null || globalCombat.getCombatTemplate() == null) return null;
        val template = globalCombat.getCombatTemplate().get(name);
        return template != null ? template.getProperty() : null;
    }

    protected void fillFightProps(ConfigEntityGadget configGadget) {
        if (getFightProperties() == null) {
            return;
        }
        // As official, all that's sent for a gadget without HP, or without a config. See GameEntity#hasNoHp
        setFightProperty(FightProperty.FIGHT_PROP_CUR_HP, 0f);
        if (configGadget == null) {
            return;
        }
        var combatProperties = resolveCombatProperty(configGadget);
        val prop = GameData.getGadgetPropDataMap().get(this.gadgetId);
        val curve = GameData.getGadgetCurveDataMap().get(getLevel());
        if (combatProperties == null) {
            if (prop == null || curve == null) return;
            combatProperties = new ConfigCombatProperty();
        }

        var targetHp = combatProperties.getHP();
        var atk = combatProperties.getAttack();
        var def = combatProperties.getDefence();

        // The gadget's prop excel row, grown to its level, in place of the config's, e.g. an electro crystal ore's attack,
        // 0 in its config. As official: matched exactly for gadget 70510005 at levels 84, 90 and 98
        if (prop != null && curve != null) {
            targetHp = prop.getHp() * curve.getMultByProp(prop.getHpCurve());
            atk = prop.getAttack() * curve.getMultByProp(prop.getAttackCurve());
            def = prop.getDefense() * curve.getMultByProp(prop.getDefenseCurve());
        }

        setFightProperty(FightProperty.FIGHT_PROP_MAX_HP, targetHp);
        setFightProperty(FightProperty.FIGHT_PROP_BASE_HP, targetHp);
        if (combatProperties.isInvincible()) {
            targetHp = Float.POSITIVE_INFINITY;
        }
        setFightProperty(FightProperty.FIGHT_PROP_CUR_HP, targetHp);

        setFightProperty(FightProperty.FIGHT_PROP_BASE_ATTACK, atk);
        setFightProperty(FightProperty.FIGHT_PROP_CUR_ATTACK, atk);

        setFightProperty(FightProperty.FIGHT_PROP_BASE_DEFENSE, def);
        setFightProperty(FightProperty.FIGHT_PROP_CUR_DEFENSE, def);

        setCombatLockHP(combatProperties.isLockHP());

        if (combatProperties.isUseCreatorProperty()) {
            useCreatorProperties();
        }
    }

    /**
     * The creator's properties, e.g. its attack for the gadget's damage. The gadget keeps its own HP when it has one: the
     * creator may be dead, e.g. for a gadget created on its kill. Without one, it takes the creator's max HP, at full, e.g. a
     * hilichurl's shield (MonEquip_Shield_01, whose combat property is only useCreatorProperty), else broken by any hit.
     * TODO may not be complete: which properties are taken from the creator, and which are kept, is assumed, as is the
     *  shield's HP being its monster's max HP. A client gadget creator has no properties on the server, e.g. Albedo's
     *  Solar Isotoma for its elevator: its owner's are needed
     */
    private void useCreatorProperties() {
        val creator = getCreator();
        if (creator == null || creator.getFightProperties() == null) {
            Grasscutter.getLogger().warn("Gadget {} ({}) uses its creator's properties, but has no creator", this.gadgetId, getId());
            return;
        }
        val hpProps = List.of(FightProperty.FIGHT_PROP_MAX_HP, FightProperty.FIGHT_PROP_BASE_HP, FightProperty.FIGHT_PROP_CUR_HP);
        val ownHp = hpProps.stream().map(this::getFightProperty).toList();
        getFightProperties().putAll(creator.getFightProperties());
        if (ownHp.get(0) > 0) {
            for (int i = 0; i < hpProps.size(); i++) setFightProperty(hpProps.get(i), ownHp.get(i));
        } else {
            setFightProperty(FightProperty.FIGHT_PROP_CUR_HP, getFightProperty(FightProperty.FIGHT_PROP_MAX_HP));
        }
    }

    /** The entity this gadget was created by: given by its create config, e.g. a killed monster, else its prop owner */
    @Nullable
    public GameEntity<?> getCreator() {
        val creator = getSpawnConfig().getCreator();
        return creator != null ? creator : getPropOwnerEntity();
    }

    /*
     * Ability Related
     */

    /**
     * The gadget's abilities, in the order the client instances them: the default non-humanoid move abilities, for a gadget
     * moving non-humanoidly, then its config's own.
     * TODO gadget affixes, from the spawn, would come first, all pre-add
     */
    @Override
    public Collection<ConfigAbilityData> getAbilityData() {
        if (this.configGadget == null) return null;
        val abilities = new ArrayList<ConfigAbilityData>();
        if (hasNonHumanoidMove()) {
            for (val name : GameData.getConfigGlobalCombat().getDefaultAbilities().getNonHumanoidMoveAbilities()) {
                val entry = new ConfigAbilityData();
                entry.abilityName = name;
                abilities.add(entry);
            }
        }
        if (this.configGadget.getAbilities() != null) abilities.addAll(this.configGadget.getAbilities());
        return abilities;
    }

    /**
     * The move types the client treats as non-humanoid, the 3.2 list, as matched on official captures up to 7.0. In 7.0,
     * ConfigSimpleMove isn't in the configs by name: it may be one of their obfuscated move types
     */
    private static final Set<String> NON_HUMANOID_MOVE_TYPES = Set.of(
        "ConfigSimpleMove", "ConfigRigidbodyMove", "ConfigAnimatorMove", "ConfigMixinDriveMove");

    /**
     * A move component, by the excel's hasMove, of a non-humanoid type. A move block in the config isn't enough: some
     * gadgets have one with hasMove false, and get no non-humanoid move abilities
     */
    private boolean hasNonHumanoidMove() {
        if (this.gadgetData == null || !this.gadgetData.isHasMove()) return false;
        val move = this.configGadget.getMove();
        return move != null && move.getType() != null && NON_HUMANOID_MOVE_TYPES.contains(move.getType());
    }

    @Override
    public AbilityManager getAbilityTargetManager() {
        return getWorld().getHost().getAbilityManager();
    }

    @Override
    public void onInteract(Player player, GadgetInteractReq interactReq) {
        if(!isInteractEnabled()) return;

        if (this.getContent() == null) {
            return;
        }

        boolean shouldDelete = this.getContent().onInteract(player, interactReq);

        if (shouldDelete) {
            this.getScene().killEntity(this);
        }
    }

    public void setState(int state) {
        this.state = state;
    }

    public void updateState(int state) {
        if(state == this.getState()) return; //Don't triggers events

        val oldState = this.getState();
        this.setState(state);
        ticksSinceStateChange = getScene().getSceneTimeSeconds();
        this.getScene().broadcastPacket(new PacketGadgetStateNotify(this, state));
        getScene().getScriptManager().callEvent(new ScriptArgs(this.getGroupId(), EventType.EVENT_GADGET_STATE_CHANGE)
            .setParam1(state)
            .setParam2(this.getConfigId())
            .setParam3(oldState)
            .setSourceEntityId(getId()));
        getScene().getPlayers().forEach(player ->
                player.getQuestManager().queueEvent(QuestContent.QUEST_CONTENT_GADGET_STATE_CHANGE,
                        String.valueOf(state),
                        this.getGroupId(),
                        this.getConfigId()));
    }
}
