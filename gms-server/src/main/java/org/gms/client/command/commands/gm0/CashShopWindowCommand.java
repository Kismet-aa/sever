package org.gms.client.command.commands.gm0;

import org.gms.client.Client;
import org.gms.client.command.Command;
import org.gms.net.server.channel.handlers.CashShopWindowHandler;
import org.gms.util.I18nUtil;

public class CashShopWindowCommand extends Command {
    {
        setDescription(I18nUtil.getMessage("CashShopWindowCommand.message1"));
    }

    @Override
    public void execute(Client c, String[] params) {
        // Push the full windowed-shop state (Open + Index + Cash) to the client. The client
        // opens the window as soon as it receives the Open packet, so this single call is the
        // generic entry point for launching the windowed cash shop from any trigger.
        CashShopWindowHandler.sendOpen(c);
        c.getPlayer().dropMessage(5, I18nUtil.getMessage("CashShopWindowCommand.message2"));
    }
}
