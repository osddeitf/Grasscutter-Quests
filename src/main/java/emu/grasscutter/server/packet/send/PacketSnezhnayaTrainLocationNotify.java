package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.net.packet.BaseTypedPacket;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.CurveRouteInfo;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.train.SnezhnayaTrainLocationNotify;

/** Where the player's train is, for its icon on the map */
public class PacketSnezhnayaTrainLocationNotify extends BaseTypedPacket<SnezhnayaTrainLocationNotify> {
    // TODO: the state and the stations, only during a trip
    public PacketSnezhnayaTrainLocationNotify(EntityGadget train, CurveRouteInfo route) {
        super(new SnezhnayaTrainLocationNotify());
        proto.setPos(train.getPosition().toProto());
        // the same field name isn't the same thing in both: a curve group here, a point of the curve in the route
        proto.setCurveId(route.getCurveGroupId());
        proto.setCurvePointIndex(route.getCurveId());
    }
}
