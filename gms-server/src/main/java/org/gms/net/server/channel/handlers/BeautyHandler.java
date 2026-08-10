package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.SkinColor;
import org.gms.client.Stat;
import org.gms.client.inventory.Inventory;
import org.gms.client.inventory.InventoryType;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.manipulator.InventoryManipulator;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.beauty.BeautyData;
import org.gms.server.beauty.BeautyPackets;
import org.gms.server.beauty.AppearanceOverlayStorage;
import org.gms.server.beauty.BeautyStorage;
import org.gms.util.PacketCreator;

import java.util.List;

public final class BeautyHandler extends AbstractPacketHandler {
    private static final int ACTION_REQUEST = 0;
    private static final int ACTION_SAVE = 1;
    private static final int ACTION_APPLY = 2;
    private static final int ACTION_DELETE = 3;
    private static final int ACTION_UNLOCK = 4;
    private static final int ACTION_APPLY_ANIME = 5;

    private static final int TYPE_HAIR = 0;
    private static final int TYPE_FACE = 1;
    private static final int TYPE_SKIN = 2;
    private static final int TYPE_ANIME = 3;
    private static final int SLOT_COUNT = 6;
    private static final int BEAUTY_ITEM_ID = 5920000;

    @Override
    public void handlePacket(InPacket p, Client c) {
        Character chr = c.getPlayer();
        if (chr == null) {
            return;
        }
        int action = p.readByte();
        switch (action) {
            case ACTION_REQUEST -> sendData(c, chr);
            case ACTION_SAVE -> {
                int slot = p.readByte();
                int type = p.readByte();
                handleSave(c, chr, slot, type);
            }
            case ACTION_APPLY -> {
                int slot = p.readByte();
                int type = p.readByte();
                handleApply(c, chr, slot, type);
            }
            case ACTION_DELETE -> {
                int slot = p.readByte();
                int type = p.readByte();
                handleDelete(c, chr, slot, type);
            }
            case ACTION_UNLOCK -> {
                int itemPos = p.readShort();
                handleUnlock(c, chr, itemPos);
            }
            case ACTION_APPLY_ANIME -> {
                int itemId = p.readInt();
                handleApplyAnime(c, chr, itemId);
            }
            default -> {
            }
        }
    }

    public static void sendData(Client c, Character chr) {
        int unlocked = BeautyStorage.getUnlockedSlots(chr.getId());
        List<BeautyData> rows = BeautyStorage.loadAll(chr.getId());
        c.sendPacket(BeautyPackets.beautyData(unlocked, rows, chr.getAnimeCapOverlay()));
    }

    private void handleUnlock(Client c, Character chr, int itemPos) {
        int unlocked = BeautyStorage.getUnlockedSlots(chr.getId());
        if (unlocked < SLOT_COUNT) {
            Item item = chr.getInventory(InventoryType.CASH).getItem((short) itemPos);
            if (item != null && item.getItemId() == BEAUTY_ITEM_ID) {
                InventoryManipulator.removeFromSlot(c, InventoryType.CASH, (short) itemPos, (short) 1, false);
                BeautyStorage.setUnlockedSlots(chr.getId(), unlocked + 1);
            }
        }
        sendData(c, chr);
    }

    private void handleSave(Client c, Character chr, int slot, int type) {
        if (!isValid(slot, type)) {
            return;
        }
        if (type != TYPE_ANIME && slot >= BeautyStorage.getUnlockedSlots(chr.getId())) {
            return;
        }
        BeautyData data;
        if (type == TYPE_ANIME) {
            int animeId = AppearanceOverlayStorage.getAnimeIdAt(slot);
            if (animeId == 0) {
                return;
            }
            data = new BeautyData(chr.getId(), slot, TYPE_ANIME,
                    0, 0, 0, 0, 0, 0, 0, 0, 0, 0, animeId);
        } else {
            Inventory equipped = chr.getInventory(InventoryType.EQUIPPED);
            data = new BeautyData(
                    chr.getId(), slot, type,
                    chr.getGender(), chr.getSkinColor().getId(), chr.getHair(), chr.getFace(),
                    equippedId(equipped, -1), equippedId(equipped, -5), equippedId(equipped, -6),
                    equippedId(equipped, -7), equippedId(equipped, -11), equippedId(equipped, -111));
        }
        BeautyStorage.save(data);
        sendData(c, chr);
    }

    private void handleApply(Client c, Character chr, int slot, int type) {
        if (!isValid(slot, type)) {
            return;
        }
        BeautyData match = null;
        for (BeautyData d : BeautyStorage.loadAll(chr.getId())) {
            if (d.slot() == slot && d.type() == type) {
                match = d;
                break;
            }
        }
        if (match == null) {
            c.getPlayer().dropMessage("Beauty apply: no saved data for slot=" + slot + " type=" + type);
            return;
        }
        if (type == TYPE_HAIR) {
            chr.setHair(match.hair());
            chr.updateSingleStat(Stat.HAIR, match.hair());
        } else if (type == TYPE_FACE) {
            chr.setFace(match.face());
            chr.updateSingleStat(Stat.FACE, match.face());
        } else if (type == TYPE_ANIME) {
            if (!AppearanceOverlayStorage.isAnimeCapValid(match.animeId())) {
                c.getPlayer().dropMessage("Beauty anime apply: invalid animeId=" + match.animeId());
                return;
            }
            chr.setAnimeCapOverlay(match.animeId());
            c.getPlayer().dropMessage("Beauty anime apply: slot=" + slot + " animeId=" + match.animeId());
            // 给其他人广播 updateCharLook（equipChanged 会做）
            // 关键：给本地玩家发 updateSingleStat(HAIR) 触发客户端原生 Avatar 重载
            // 客户端 ApplyAnimeToPlayerAvatar 已把 animeId 写入 m_avatarLook 帽槽，
            // 此处 UPDATE_STATS 会让客户端重建 Avatar 并读到已写入的帽槽
            c.sendPacket(PacketCreator.updateCharLook(c, chr));
            chr.updateSingleStat(Stat.HAIR, chr.getHair());
        } else {
            SkinColor sc = SkinColor.getById(match.skin());
            if (sc != null) {
                chr.setSkinColor(sc);
                chr.updateSingleStat(Stat.SKIN, match.skin());
            }
        }
        chr.equipChanged();
        sendData(c, chr);
    }

    private void handleDelete(Client c, Character chr, int slot, int type) {
        if (!isValid(slot, type)) {
            return;
        }
        BeautyStorage.delete(chr.getId(), slot, type);
        sendData(c, chr);
    }

    private void handleApplyAnime(Client c, Character chr, int itemId) {
        // itemId==0 表示还原（去掉动漫皮肤覆盖）；其余必须是白名单内的皮肤，否则拒绝（防作弊）
        if (!AppearanceOverlayStorage.isAnimeCapValid(itemId)) {
            c.getPlayer().dropMessage("Beauty anime quick-apply: invalid animeId=" + itemId);
            return;
        }
        chr.setAnimeCapOverlay(itemId);
        c.getPlayer().dropMessage("Beauty anime quick-apply: animeId=" + itemId);
        c.sendPacket(PacketCreator.updateCharLook(c, chr));
        chr.updateSingleStat(Stat.HAIR, chr.getHair());
        chr.equipChanged();  // 广播新外观给同图其他人
    }

    private static boolean isValid(int slot, int type) {
        return slot >= 0 && slot < SLOT_COUNT
                && (type == TYPE_HAIR || type == TYPE_FACE || type == TYPE_SKIN || type == TYPE_ANIME);
    }

    private static int equippedId(Inventory equipped, int slot) {
        Item item = equipped.getItem((short) slot);
        return item == null ? 0 : item.getItemId();
    }
}
