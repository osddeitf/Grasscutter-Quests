package emu.grasscutter.server.packet.send.movement;

import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.net.packet.BaseTypedPacket;
import lombok.val;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.CurveRouteInfo;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.EntityStartCurveMoveNotify;

public class PacketEntityStartCurveMoveNotify extends BaseTypedPacket<EntityStartCurveMoveNotify> {
    /** Started now, at the scene time */
    public PacketEntityStartCurveMoveNotify(GameEntity<?> entity, int curveGroupId, float speed) {
        super(new EntityStartCurveMoveNotify());
        proto.setEntityId(entity.getId());
        val routeInfo = new CurveRouteInfo();
        routeInfo.setCurveGroupId(curveGroupId);
        routeInfo.setStartTime(entity.getScene().getSceneTime());
        routeInfo.setStarted(true);
        routeInfo.setSpeed(speed);
        proto.setCurveRouteInfo(routeInfo);
    }

    public PacketEntityStartCurveMoveNotify(GameEntity<?> entity, CurveRouteInfo routeInfo) {
        super(new EntityStartCurveMoveNotify());
        proto.setEntityId(entity.getId());
        proto.setCurveRouteInfo(routeInfo);
    }
}
