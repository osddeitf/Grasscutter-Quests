package emu.grasscutter.server.packet.send.movement;

import emu.grasscutter.game.entity.EntitySnezhnayaTrain;
import emu.grasscutter.net.packet.BaseTypedPacket;
import lombok.val;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.train.SnezhnayaTrainLocationNotify;

/** Where the player's train is and its trip if any, for its icon on the map */
public class PacketSnezhnayaTrainLocationNotify extends BaseTypedPacket<SnezhnayaTrainLocationNotify> {
    public PacketSnezhnayaTrainLocationNotify(EntitySnezhnayaTrain train) {
        super(new SnezhnayaTrainLocationNotify());
        proto.setPos(train.getPosition().toProto());
        val route = train.getCurveRouteInfo();
        // the same field name isn't the same thing in both: a curve group here, a point of the curve in the route
        proto.setCurveId(route.getCurveGroupId());
        proto.setCurvePointIndex(route.getCurveId());

        val stations = train.getStations();
        if (stations.isEmpty()) return;
        proto.setState(train.getTripState());
        proto.setSourceId(stations.get(0));
        proto.setTargetStationId(stations.get(stations.size() - 1));
        proto.setStationIdList(stations);
        proto.setPassedStationIdList(train.getPassedStations());
    }
}
