package org.gms.server.beauty;

import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;

/**
 * 美容外观相关下行封包。
 *
 * 美容院独立窗口已废弃（功能融合进商城 cashshop 窗口）：0x174 槽位管理协议
 * （beautyOpen/beautyData、beautystorage/beautyunlock 表）全部移除。
 * 本类仅保留"登录时主动下发动漫皮肤覆盖"（RESP_ANIME_LOGIN）——这是动漫皮肤
 * 幻化在重启后恢复的关键，来源 DB char_appearance.anime_cap_overlay，不依赖美容院窗口。
 */
public class BeautyPackets {
    // 登录时主动下发当前动漫皮肤覆盖（来源数据库 char_appearance.anime_cap_overlay）。
    // 客户端无需打开美容院即可应用，修复“重启服务器后动漫皮肤失效”。payload=currentAnimeCapOverlay(int)。
    private static final int RESP_ANIME_LOGIN = 2;

    public static Packet animeOverlayOnLogin(int currentAnimeCapOverlay) {
        OutPacket p = OutPacket.create(SendOpcode.BEAUTY_RESULT);
        p.writeByte(RESP_ANIME_LOGIN);
        p.writeInt(currentAnimeCapOverlay);
        return p;
    }
}
