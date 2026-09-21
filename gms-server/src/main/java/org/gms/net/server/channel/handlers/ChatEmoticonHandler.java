package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.util.PacketCreator;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * RecvOpcode.CHAT_EMOTICON = 0x3732：客户端在表情面板里选中了一个聊天表情。
 *
 * <p>Wire: {@code int emoticonId}，与客户端资源
 * {@code Effect/ChatEmoticon.img/DynamicN/<id>/effect} 一一对应。</p>
 *
 * <p>服务端只做合法性校验（必须在白名单内），然后向同一地图内所有角色广播 0x3733；
 * 客户端收到后在对应角色头顶叠加对话气泡（静态）与表情动画（循环播放），约 3 秒后自行消失。
 * 头顶表现是纯客户端渲染，服务端不保存任何状态。</p>
 */
public final class ChatEmoticonHandler extends AbstractPacketHandler {

    // 与客户端 chatemoticon.cpp 的 ID 表严格一致，改动必须两边同步
    private static final int[] DYNAMIC0 = {
            100001, 100002, 100003, 100004, 100005, 100006, 100007, 100008,
            100009, 100010, 101001, 101002, 101003, 101004, 101005, 101006,
            101007, 101008, 101009, 101010, 102001, 102002, 102003, 102004,
            102005, 102006, 102007, 102008, 102009, 102010, 102011, 102012,
            102013, 102014, 102015, 102016, 102017, 102018, 102019, 102020,
            102021, 102022, 102023, 102024, 103001, 103002, 103003, 103004,
            103005, 103006, 103007, 104001, 104002, 104003, 104004, 104005,
            105001, 105002, 105003, 105004, 106001, 106002, 106003, 106004,
            106005, 106006, 107001, 107002, 107003, 107004, 107005, 107006,
            108000, 108001, 108002, 108003, 108004, 108005, 108006, 108007,
            108008, 108009, 108010, 108011, 108012, 108013, 108014, 108015,
            108016, 108017, 108018, 108019, 108020, 108021, 108022, 108023,
            108024, 108027, 108025, 108026
    };

    private static final int[] DYNAMIC1 = {
            200001, 200002, 200003, 200004, 200005, 201001, 201002, 201003,
            201004, 202001, 202002, 202003, 202004, 203001, 203002, 203003,
            203004, 203005, 203006, 204001, 204002, 204003, 204004, 204005,
            204006, 205001, 205002, 205003, 205004, 205005, 205006, 206001,
            206002, 206003, 206004, 206005, 206006, 207001, 207002, 207003,
            207004, 207005, 207006, 208000, 208001, 208002, 208003
    };

    private static final int[] DYNAMIC2 = {
            300120, 300001, 300002, 300003, 300004, 300005, 300006, 300007,
            300008, 300009, 300010, 300011, 300012, 300013, 300014, 300015,
            300016, 300017, 300018, 300019, 300020, 300021, 300022, 300023,
            300024, 300025, 300026, 300027, 300028, 300029, 300030, 300031,
            300032, 300033, 300034, 300035, 300036, 300037, 300038, 300039,
            300040, 300041, 300042, 300043, 300044, 300045, 300046, 300047,
            300048, 300049, 300050, 300051, 300052, 300053, 300054, 300055,
            300056, 300057, 300058, 300059, 300060, 300061, 300062, 300063,
            300064, 300065, 300066, 300067, 300068, 300069, 300070, 300071,
            300072, 300073, 300074, 300075, 300076, 300077, 300078, 300079,
            300080, 300081, 300082, 300083, 300084, 300085, 300086, 300087,
            300088, 300089, 300090, 300091, 300092, 300093, 300094, 300095,
            300096, 300097, 300098, 300099, 300100, 300101, 300102, 300103,
            300104, 300105, 300106, 300107, 300108, 300109, 300110, 300111,
            300112, 300113, 300114, 300115, 300116, 300117, 300118, 300119
    };

    private static final int[] DYNAMIC3 = {301000, 301001, 301002};

    private static final Set<Integer> VALID_IDS;

    static {
        Set<Integer> ids = new HashSet<>();
        addAll(ids, DYNAMIC0);
        addAll(ids, DYNAMIC1);
        addAll(ids, DYNAMIC2);
        addAll(ids, DYNAMIC3);
        VALID_IDS = Collections.unmodifiableSet(ids);
    }

    private static void addAll(Set<Integer> target, int[] source) {
        for (int id : source) {
            target.add(id);
        }
    }

    @Override
    public void handlePacket(InPacket p, Client c) {
        Character player = c.getPlayer();
        if (player == null) {
            return;
        }
        int emoticonId = p.readInt();
        if (!VALID_IDS.contains(emoticonId)) {
            // 非法 id（外挂/版本不一致）直接丢弃，不回包、不广播
            return;
        }
        if (player.getMap() == null) {
            return;
        }
        // 同地图广播（含发起者自己），客户端据此在角色头顶播放气泡 + 表情动画
        player.getMap().broadcastMessage(PacketCreator.chatEmoticon(player.getId(), emoticonId));
    }
}
