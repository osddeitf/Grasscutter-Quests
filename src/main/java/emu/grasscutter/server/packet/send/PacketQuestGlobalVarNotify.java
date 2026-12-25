package emu.grasscutter.server.packet.send;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.BaseTypedPacket;
import lombok.val;
import org.anime_game_servers.multi_proto.gi.messages.quest.variable.QuestGlobalVar;
import org.anime_game_servers.multi_proto.gi.messages.quest.variable.QuestGlobalVarNotify;

import java.util.List;
import java.util.TreeSet;

public class PacketQuestGlobalVarNotify extends BaseTypedPacket<QuestGlobalVarNotify> {
    public PacketQuestGlobalVarNotify(Player player) {
        super(new QuestGlobalVarNotify(toProto(player)));
    }

    // the changed variables, plus the ones that don't start at 0
    private static List<QuestGlobalVar> toProto(Player player) {
        val ids = new TreeSet<>(player.getQuestGlobalVariables().keySet());
        GameData.getQuestGlobalVarDataMap().values().stream()
            .filter(data -> data.getDefaultValue() != 0)
            .forEach(data -> ids.add(data.getId()));
        return ids.stream().map(id -> {
            val variable = new QuestGlobalVar();
            variable.setKey(id);
            variable.setValue(player.getQuestManager().getQuestGlobalVarValue(id));
            return variable;
        }).toList();
    }
}
