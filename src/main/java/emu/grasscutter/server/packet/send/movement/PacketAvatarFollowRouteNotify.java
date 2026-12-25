package emu.grasscutter.server.packet.send.movement;

import emu.grasscutter.data.common.ScenePointArrayData.PointArrayPoint;
import emu.grasscutter.game.mechanics.MovementMechanics.RouteMove;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.BaseTypedPacket;
import lombok.val;
import org.anime_game_servers.multi_proto.gi.messages.mechanics.movement.AvatarFollowRouteNotify;
import org.anime_game_servers.multi_proto.gi.messages.scene.entity.Route;

public class PacketAvatarFollowRouteNotify extends BaseTypedPacket<AvatarFollowRouteNotify> {
    public PacketAvatarFollowRouteNotify(Player player, RouteMove move) {
        super(new AvatarFollowRouteNotify());
        val route = new Route();
        route.setRoutePoints(move.getPoints().stream().map(PointArrayPoint::toProto).toList());

        proto.setEntityId(player.getTeamManager().getCurrentAvatarEntity().getId());
        proto.setTemplateId(move.getTemplateId());
        proto.setRoute(route);
        proto.setStartSceneTimeMs(player.getScene().getSceneTime());
    }
}
