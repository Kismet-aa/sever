/*
    This file is part of the HeavenMS MapleStory Server
    Copyleft (L) 2016 - 2019 RonanLana

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as
    published by the Free Software Foundation version 3 as published by
    the Free Software Foundation. You may not use, modify or distribute
    this program under any other version of the GNU Affero General Public
    License.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Affero General Public License for more details.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package org.gms.client.creator.veteran;

import org.gms.client.Client;
import org.gms.client.Job;
import org.gms.client.creator.CharacterFactory;
import org.gms.client.creator.CharacterFactoryRecipe;
import org.gms.client.inventory.InventoryType;
import org.gms.config.GameConfig;
import org.gms.constants.id.ItemId;
import org.gms.constants.id.MapId;

/**
 * 暗影双刀（Dark DualBlade）角色创建器。
 * 客户端以种族值 8 复用原生第 9 职业槽发起创建，创建后为新手 {@link Job#BEGINNER}(job=0, 1级)，
 * subJob=1 标记双刀（新手期即可装备 katara）。
 * 转职链：新手(0,10级)->飞侠(400,20级)->见习刀客(430,30级)->双刀客(431,55级)->双刀侠(432,70级)
 * ->血刀(433,120级)->暗影双刀(434)，由黑暗之主 NPC(1052001) 的双刀分支推进。
 * 初始装备沿用盗贼系（stealer）外观，武器直接使用客户端传入的合法短刀/刀（Katara）。
 *
 * @author RonanLana (adapted)
 */
public class DualBladeCreator extends CharacterFactory {
    private static final int[] equips = {ItemId.DARK_BROWN_STEALER, ItemId.RED_STEAL, ItemId.DARK_BROWN_STEALER_PANTS,
            ItemId.RED_STEAL_PANTS, ItemId.BRONZE_CHAIN_BOOTS};

    private static CharacterFactoryRecipe createRecipe(Job job, int level, int map, int top, int bottom, int shoes, int weapon) {
        CharacterFactoryRecipe recipe = new CharacterFactoryRecipe(job, level, map, top, bottom, shoes, weapon);

        recipe.setDex(25);          // 一转飞侠要求 DEX25，创建即满足，10级可直接转 400
        recipe.setSubJob(1);        // 双刀标记：新手期即可穿 katara

        recipe.setMeso(100000);

        giveItem(recipe, ItemId.WHITE_POTION, 100, InventoryType.USE);
        giveItem(recipe, ItemId.BLUE_POTION, 100, InventoryType.USE);
        giveItem(recipe, ItemId.RELAXER, 1, InventoryType.SETUP);

        return recipe;
    }

    private static void giveItem(CharacterFactoryRecipe recipe, int itemid, int quantity, InventoryType itemType) {
        recipe.addStartingItem(itemid, quantity, itemType);
    }

    public static int createCharacter(Client c, String name, int face, int hair, int skin, int top, int bottom, int shoes, int weapon, int gender) {
        int iMapID = MapId.MUSHROOM_TOWN;
        if (GameConfig.getServerBoolean("use_beidou_beginner_map")) {
            iMapID = MapId.BEIDOU_BEGINNER;
        }

        return createNewCharacter(c, name, face, hair, skin, gender, createRecipe(Job.BEGINNER, 1, iMapID, equips[gender], equips[2 + gender], equips[4], weapon));
    }
}
