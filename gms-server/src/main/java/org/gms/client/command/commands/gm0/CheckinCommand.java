package org.gms.client.command.commands.gm0;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.command.Command;
import org.gms.server.DailyCheckinRewards;
import org.gms.util.PacketCreator;

/**
 * @checkin / @daily — opens the Daily Check-In window. refreshCheckin() is idempotent (keyed by the
 * 24h timestamp), so running this any time is safe; sending the snapshot opens the window even when
 * there's nothing to claim yet (and reports the remaining cooldown).
 */
public class CheckinCommand extends Command {
    {
        setDescription("Open the Daily Check-In window.");
    }

    @Override
    public void execute(Client c, String[] params) {
        Character player = c.getPlayer();
        if (player.getLevel() < DailyCheckinRewards.MIN_LEVEL) {
            player.dropMessage(6, "每日签到需要等级达到 " + DailyCheckinRewards.MIN_LEVEL + " 级。");
            return;
        }
        if (!DailyCheckinRewards.isPublished()) {
            player.dropMessage(6, "每日签到功能暂未开放。");
            return;
        }
        int claimable = player.refreshCheckin();
        int viewDay = claimable >= 1 ? claimable : player.getCheckinDay();
        c.sendPacket(PacketCreator.dailyCheckinSnapshot(viewDay, player.getCheckinClaimed(), 0));
        if (claimable < 1) {
            long secs = player.getCheckinCooldownSeconds();
            long h = secs / 3600, m = (secs % 3600) / 60;
            player.dropMessage(6, "每日签到：下次奖励还需等待 " + h + " 小时 " + m + " 分钟。");
        }
    }
}
