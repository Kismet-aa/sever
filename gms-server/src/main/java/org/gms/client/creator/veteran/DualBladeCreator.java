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
import org.gms.server.ItemInformationProvider;

/**
 * 暗影双刀角色创建器。
 * 双刀在 UI 上为独立选项，代码层面属冒险家 subJob 体系：创建即 1级 新手(0) + subJob=1
 * （对齐 gms-95，见 kinoko JobConstants.isDualJobBorn）。转职链：
 * 1级 新手(0) -> 10级 400 飞侠 -> 20级 430 见习刀客 -> 30级 431 双刀客 -> 55级 432 双刀侠 -> 70级 433 血刀 -> 120级 434 暗影双刀。
 */
public class DualBladeCreator extends CharacterFactory {
    private static final int[] equips = {ItemId.DARK_BROWN_STEALER, ItemId.RED_STEAL, ItemId.DARK_BROWN_STEALER_PANTS,
            ItemId.RED_STEAL_PANTS, ItemId.BRONZE_CHAIN_BOOTS};
    private static final int[] startingHpMp = {50, 5};

    private static CharacterFactoryRecipe createRecipe(Job job, int level, int map, int top, int bottom, int shoes, int weapon) {
        CharacterFactoryRecipe recipe = new CharacterFactoryRecipe(job, level, map, top, bottom, shoes, weapon);
        ItemInformationProvider ii = ItemInformationProvider.getInstance();

        recipe.setDex(25);
        recipe.setLuk(25);
        recipe.setRemainingAp(0);
        recipe.setRemainingSp(3);
        recipe.setSubJob(1);   // 双刀标记：subJob=1（创建即 400 飞侠，转职走双刀线）

        recipe.setMaxHp(startingHpMp[0]);
        recipe.setMaxMp(startingHpMp[1]);

        recipe.setMeso(100000);

        giveItem(recipe, ItemId.WHITE_POTION, 100, InventoryType.USE);
        giveItem(recipe, ItemId.BLUE_POTION, 100, InventoryType.USE);
        giveItem(recipe, ItemId.RELAXER, 1, InventoryType.SETUP);

        return recipe;
    }

    private static void giveEquipment(CharacterFactoryRecipe recipe, ItemInformationProvider ii, int equipid) {
        recipe.addStartingEquipment(ii.getEquipById(equipid));
    }

    private static void giveItem(CharacterFactoryRecipe recipe, int itemid, int quantity, InventoryType itemType) {
        recipe.addStartingItem(itemid, quantity, itemType);
    }

    public static int createCharacter(Client c, String name, int face, int hair, int skin, int top, int bottom, int shoes, int weapon, int gender) {
        int map = MapId.MUSHROOM_TOWN;
        if (GameConfig.getServerBoolean("use_beidou_beginner_map")) {
            map = MapId.BEIDOU_BEGINNER;
        }
        return createNewCharacter(c, name, face, hair, skin, gender, createRecipe(Job.BEGINNER, 1, map, top, bottom, shoes, weapon));
    }
}
