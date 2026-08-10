package org.gms.client.command.commands.gm6;

import org.gms.client.Character;
import org.gms.client.Client;
import org.gms.client.command.Command;
import org.gms.manager.ServerManager;
import org.gms.service.HyperSkillService;

public class HyperPointsCommand extends Command {
    {
        setDescription("设置/查看 Hyper Skill 点数");
    }

    @Override
    public void execute(Client c, String[] params) {
        Character player = c.getPlayer();
        HyperSkillService hyperSkillService = ServerManager.getApplicationContext().getBean(HyperSkillService.class);

        if (params.length == 0) {
            int points = hyperSkillService.getPoints(player.getId());
            player.message("当前 Hyper Skill 点数: " + points);
            return;
        }

        try {
            int points = Integer.parseInt(params[0]);
            hyperSkillService.setPoints(player.getId(), points);
            hyperSkillService.syncPoints(player);
            player.message("Hyper Skill 点数已设置为: " + points);
        } catch (NumberFormatException e) {
            player.message("用法: !hyperpoints [点数]");
        }
    }
}