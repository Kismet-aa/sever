/*
    Daily Check-In window — server side.

    A 28-day login-streak grid, gated to one claim per 24 hours. Streak state lives on Character
    (checkinDay / checkinClaimed / checkinLastClaim). The client only REQUESTS; the server is the
    source of truth: it normalizes the streak by timestamp, validates the claim, grants the reward
    (server.DailyCheckinRewards), and replies with a fresh snapshot (PacketCreator.dailyCheckinSnapshot).

    Wire (client -> server, RecvOpcode.DAILY_CHECKIN = 0x11A):
      byte action  0 = OPEN (just snapshot), 1 = CLAIM
      CLAIM : byte day (1..28)
    Reply (SendOpcode.DAILY_CHECKIN = 0x17C) after every action.
*/
package org.gms.net.server.channel.handlers;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.log.GameLogger;
import org.gms.manager.ServerManager;
import org.gms.net.AbstractPacketHandler;
import org.gms.net.packet.InPacket;
import org.gms.server.DailyCheckinRewards;
import org.gms.service.DailyCheckinService;
import org.gms.util.PacketCreator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DailyCheckinHandler extends AbstractPacketHandler {

    private static final Logger log = LoggerFactory.getLogger(DailyCheckinHandler.class);
    private static final int REQ_OPEN = 0, REQ_CLAIM = 1;

    @Override
    public void handlePacket(InPacket p, Client c) {
        Character player = c.getPlayer();
        if (player == null) {
            return;
        }
        // 未上架时不向客户端发包（OPEN/CLAIM 一律拦截）
        if (!DailyCheckinRewards.isPublished()) {
            return;
        }
        int action = p.readByte();

        // Level gate (defense-in-depth; the window also isn't pushed to lower-level characters).
        if (player.getLevel() < DailyCheckinRewards.MIN_LEVEL) {
            return;
        }

        // Normalize the 24h streak and find the day claimable right now (0 = still on cooldown).
        int claimable = player.refreshCheckin();

        int justClaimed = 0;
        try {
            if (action == REQ_CLAIM) {
                int day = p.readByte();
                if (claimable >= 1 && day == claimable) {
                    if (DailyCheckinRewards.grantDay(c, day)) {
                        player.applyCheckinClaim(day);
                        player.saveCharToDB();   // persist the claim + 24h timestamp immediately
                        justClaimed = day;
                        claimable = 0;           // now on cooldown until +24h
                        // 记录领取日志：入库 daily_checkin_log（后台查询）+ 独立签到日志文件（不打印控制台、不写主日志）
                        ServerManager.getApplicationContext()
                                .getBean(DailyCheckinService.class)
                                .logClaim(player.getId(), player.getName(), c.getRemoteAddress(), day);
                        GameLogger.checkin().info("角色[{}](id={}) IP={} 领取第{}天签到奖励",
                                player.getName(), player.getId(), c.getRemoteAddress(), day);
                        // System announcement in chat (type 6 = server notice)
                        player.dropMessage(6, "每日签到 — 第 " + day + " 天奖励已领取，请查看背包。");
                    }
                }
            }
        } catch (Exception e) {
            // never let a malformed request crash the channel packet thread — but log it.
            log.warn("[DailyCheckin] action={} threw", action, e);
        }

        // currentDay sent to the client = the claimable day (if any), else the last claimed day so
        // nothing extra shows unlocked during the cooldown.
        int viewDay = claimable >= 1 ? claimable : player.getCheckinDay();
        c.sendPacket(PacketCreator.dailyCheckinSnapshot(viewDay, player.getCheckinClaimed(), justClaimed));
    }
}
