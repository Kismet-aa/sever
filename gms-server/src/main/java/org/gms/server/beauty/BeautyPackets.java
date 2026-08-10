package org.gms.server.beauty;

import org.gms.net.opcodes.SendOpcode;
import org.gms.net.packet.OutPacket;
import org.gms.net.packet.Packet;

import java.util.ArrayList;
import java.util.List;

public class BeautyPackets {
    private static final int SLOT_COUNT = 6;
    private static final int TYPE_HAIR = 0;
    private static final int TYPE_FACE = 1;
    private static final int TYPE_SKIN = 2;
    private static final int TYPE_ANIME = 3;
    private static final int RESP_OPEN = 0;
    private static final int RESP_DATA = 1;
    // 登录时主动下发当前动漫皮肤覆盖（来源数据库 char_appearance.anime_cap_overlay）。
    // 客户端无需打开美容院即可应用，修复“重启服务器后动漫皮肤失效”。payload=currentAnimeCapOverlay(int)。
    private static final int RESP_ANIME_LOGIN = 2;

    public static Packet beautyOpen() {
        OutPacket p = OutPacket.create(SendOpcode.BEAUTY_RESULT);
        p.writeByte(RESP_OPEN);
        return p;
    }

    public static Packet beautyData(int unlockedSlots, List<BeautyData> rows, int currentAnimeCapOverlay) {
        int[] hairId = new int[SLOT_COUNT];
        int[] faceId = new int[SLOT_COUNT];
        int[] skinId = new int[SLOT_COUNT];
        boolean[] hairSaved = new boolean[SLOT_COUNT];
        boolean[] faceSaved = new boolean[SLOT_COUNT];
        boolean[] skinSaved = new boolean[SLOT_COUNT];

        // 拆分动漫行（单独序列化在 header 区），其余为详细行
        List<BeautyData> animeRows = new ArrayList<>();
        List<BeautyData> detailRows = new ArrayList<>();
        for (BeautyData d : rows) {
            if (d.type() == TYPE_ANIME) {
                animeRows.add(d);
            } else {
                detailRows.add(d);
                if (d.slot() < 0 || d.slot() >= SLOT_COUNT) {
                    continue;
                }
                if (d.type() == TYPE_HAIR) {
                    hairId[d.slot()] = d.hair();
                    hairSaved[d.slot()] = true;
                } else if (d.type() == TYPE_FACE) {
                    faceId[d.slot()] = d.face();
                    faceSaved[d.slot()] = true;
                } else if (d.type() == TYPE_SKIN) {
                    skinId[d.slot()] = d.skin();
                    skinSaved[d.slot()] = true;
                }
            }
        }

        // 动漫槽位数据：前 6 个白名单 ID + 已保存状态
        int[] animeIds = new int[SLOT_COUNT];
        boolean[] animeSaved = new boolean[SLOT_COUNT];
        for (int i = 0; i < SLOT_COUNT; i++) {
            animeIds[i] = AppearanceOverlayStorage.getAnimeIdAt(i);
        }
        for (BeautyData d : animeRows) {
            if (d.slot() >= 0 && d.slot() < SLOT_COUNT) {
                animeSaved[d.slot()] = true;
            }
        }

        OutPacket p = OutPacket.create(SendOpcode.BEAUTY_RESULT);
        p.writeByte(RESP_DATA);
        p.writeByte(unlockedSlots);

        p.writeByte(SLOT_COUNT);
        for (int i = 0; i < SLOT_COUNT; i++) {
            p.writeInt(hairId[i]);
        }
        p.writeByte(SLOT_COUNT);
        for (int i = 0; i < SLOT_COUNT; i++) {
            p.writeInt(faceId[i]);
        }
        p.writeByte(SLOT_COUNT);
        for (int i = 0; i < SLOT_COUNT; i++) {
            p.writeInt(skinId[i]);
        }
        p.writeByte(SLOT_COUNT);
        for (int i = 0; i < SLOT_COUNT; i++) {
            p.writeByte(hairSaved[i] ? 1 : 0);
        }
        p.writeByte(SLOT_COUNT);
        for (int i = 0; i < SLOT_COUNT; i++) {
            p.writeByte(faceSaved[i] ? 1 : 0);
        }
        p.writeByte(SLOT_COUNT);
        for (int i = 0; i < SLOT_COUNT; i++) {
            p.writeByte(skinSaved[i] ? 1 : 0);
        }

        // === 动漫数据段（客户端在 skinSaved 之后、fullDataCount 之前解析）===
        p.writeByte(SLOT_COUNT);
        for (int i = 0; i < SLOT_COUNT; i++) {
            p.writeInt(animeIds[i]);
        }
        p.writeByte(SLOT_COUNT);
        for (int i = 0; i < SLOT_COUNT; i++) {
            p.writeByte(animeSaved[i] ? 1 : 0);
        }
        // 当前已应用的动漫皮肤覆盖（0=无），客户端用此值直接渲染
        p.writeInt(currentAnimeCapOverlay);

        // === 详细行（仅 hair/face/skin，不含 anime）===
        p.writeByte(detailRows.size());
        for (BeautyData d : detailRows) {
            p.writeByte(d.type());
            p.writeByte(d.slot());
            p.writeByte(d.gender());
            p.writeInt(d.skin());
            p.writeInt(d.hair());
            p.writeInt(d.face());
            p.writeInt(d.hat());
            p.writeInt(d.top());
            p.writeInt(d.bottom());
            p.writeInt(d.shoes());
            p.writeInt(d.weapon());
            p.writeInt(d.cashWeapon());
        }
        return p;
    }

    // 登录时主动下发当前动漫皮肤覆盖（DB 驱动，不依赖客户端本地缓存/打开美容院）
    public static Packet animeOverlayOnLogin(int currentAnimeCapOverlay) {
        OutPacket p = OutPacket.create(SendOpcode.BEAUTY_RESULT);
        p.writeByte(RESP_ANIME_LOGIN);
        p.writeInt(currentAnimeCapOverlay);
        return p;
    }
}
