<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" title="窗口化商城管理">
      <a-tabs lazy-load destroy-on-hide type="card-gutter" :default-active-key="'items'">
        <a-tab-pane key="items" title="商品货架">
          <a-space wrap class="toolbar">
            <a-button type="primary" @click="showItemForm(null)">新增商品</a-button>
            <a-button @click="reloadItems">刷新缓存</a-button>
            <a-input-number
              v-model="itemSearch.itemId"
              placeholder="物品ID"
              allow-clear
              style="width: 150px"
              @change="applySearch"
            />
            <a-button @click="applySearch">搜索</a-button>
            <span class="tip">分类与游戏内商城一致：一级分类（装备/消耗/设置/宠物/活动）+ 二级分类（帽子/脸饰…）。</span>
          </a-space>

          <a-tabs
            lazy-load
            destroy-on-hide
            v-model:active-key="topTab"
            type="line"
            class="top-tabs"
            @change="onTopTabChange"
          >
            <a-tab-pane v-for="t in topTabs" :key="t.id" :title="t.name">
              <a-tabs
                lazy-load
                destroy-on-hide
                v-if="subCats.length"
                v-model:active-key="subCat"
                type="text"
                class="sub-tabs"
                @change="onSubCatChange"
              >
                <a-tab-pane v-for="c in subCats" :key="c.cat" :title="c.name">
                  <a-table
                    :data="currentItems"
                    :loading="itemLoading"
                    row-key="id"
                    :pagination="{ pageSize: 20 }"
                    :scroll="{ x: 1500 }"
                    :bordered="{ cell: true }"
                    style="margin-top: 8px"
                  >
                    <template #columns>
                      <a-table-column title="ID" data-index="id" align="center" :width="80" />
                      <a-table-column title="物品图标" align="center" :width="70">
                        <template #cell="{ record }">
                          <img
                            :src="getIconUrl('item', record.itemId)"
                            :alt="record.itemId"
                            class="cell-icon"
                            @error="hideImg"
                          />
                        </template>
                      </a-table-column>
                      <a-table-column title="物品ID" data-index="itemId" align="center" :width="100" />
                      <a-table-column title="物品名称" data-index="itemName" align="center" :width="180" />
                      <a-table-column title="售价" data-index="price" align="center" :width="80" />
                      <a-table-column title="数量" data-index="count" align="center" :width="70" />
                      <a-table-column title="有效期" align="center" :width="80">
                        <template #cell="{ record }">{{ record.period }} 天</template>
                      </a-table-column>
                      <a-table-column title="性别" align="center" :width="80">
                        <template #cell="{ record }">
                          <a-tag v-if="record.gender === 0" color="blue">男</a-tag>
                          <a-tag v-else-if="record.gender === 1" color="red">女</a-tag>
                          <a-tag v-else color="green">通用</a-tag>
                        </template>
                      </a-table-column>
                      <a-table-column title="支付类型" align="center" :width="100">
                        <template #cell="{ record }">
                          <a-tag :color="PRICE_TYPE_COLOR[record.priceType] || 'gray'">
                            {{ PRICE_TYPE_LABEL[record.priceType] || '未知' }}
                          </a-tag>
                        </template>
                      </a-table-column>
                      <a-table-column title="支付道具" align="center" :width="100">
                        <template #cell="{ record }">
                          <span v-if="record.priceType === 2 && record.payItem">{{ record.payItem }}</span>
                          <span v-else>-</span>
                        </template>
                      </a-table-column>
                      <a-table-column title="道具数量" align="center" :width="90">
                        <template #cell="{ record }">
                          <span v-if="record.priceType === 2 && record.payQty">{{ record.payQty }}</span>
                          <span v-else>-</span>
                        </template>
                      </a-table-column>
                      <a-table-column title="状态" align="center" :width="90">
                        <template #cell="{ record }">
                          <a-tag v-if="record.enabled" color="green">上架</a-tag>
                          <a-tag v-else color="red">下架</a-tag>
                        </template>
                      </a-table-column>
                      <a-table-column title="操作" align="center" :width="160">
                        <template #cell="{ record }">
                          <a-button type="text" size="mini" @click="showItemForm(record)">编辑</a-button>
                          <a-popconfirm content="确认删除?" @ok="removeItem(record)">
                            <a-button type="text" size="mini" status="danger">删除</a-button>
                          </a-popconfirm>
                        </template>
                      </a-table-column>
                    </template>
                  </a-table>
                </a-tab-pane>
              </a-tabs>
              <a-empty v-else description="该分类暂无子分类" />
            </a-tab-pane>
          </a-tabs>
        </a-tab-pane>

        <a-tab-pane key="anime" title="动漫皮肤">
          <a-space wrap class="toolbar">
            <a-button type="primary" @click="showAnimeForm(null)">新增动漫皮肤</a-button>
            <a-button @click="loadAnime">刷新</a-button>
            <span class="tip">动漫皮肤无子分类，固定显示于游戏内「皮肤幻化」tab，支付为指定道具。</span>
          </a-space>
          <a-table
            :data="animeTable"
            :loading="animeLoading"
            row-key="id"
            :pagination="{ pageSize: 20 }"
            :bordered="{ cell: true }"
            style="margin-top: 12px"
          >
            <template #columns>
              <a-table-column title="ID" data-index="id" align="center" :width="80" />
              <a-table-column title="物品图标" align="center" :width="70">
                <template #cell="{ record }">
                  <img
                    :src="getIconUrl('item', record.itemId)"
                    :alt="record.itemId"
                    class="cell-icon"
                    @error="hideImg"
                  />
                </template>
              </a-table-column>
              <a-table-column title="物品ID" data-index="itemId" align="center" :width="100" />
              <a-table-column title="物品名称" data-index="itemName" align="center" :width="180" />
              <a-table-column title="排序" data-index="sortOrder" align="center" :width="80" />
              <a-table-column title="上架" align="center" :width="80">
                <template #cell="{ record }">
                  <a-tag v-if="record.onSale" color="green">上架</a-tag>
                  <a-tag v-else color="red">下架</a-tag>
                </template>
              </a-table-column>
              <a-table-column title="操作" align="center" :width="160">
                <template #cell="{ record }">
                  <a-button type="text" size="mini" @click="showAnimeForm(record)">编辑</a-button>
                  <a-popconfirm content="确认删除?" @ok="removeAnime(record)">
                    <a-button type="text" size="mini" status="danger">删除</a-button>
                  </a-popconfirm>
                </template>
              </a-table-column>
            </template>
          </a-table>
        </a-tab-pane>

        <a-tab-pane key="beauty" title="美发外观">
          <a-space wrap class="toolbar">
            <a-button type="primary" @click="showBeautyForm(null)">新增美发外观</a-button>
            <a-button @click="loadBeauty">刷新</a-button>
            <span class="tip">发型/脸型/肤色在游戏内「高级美容」tab下按类型分三个子分类展示；支付可配置为点券或指定道具。</span>
          </a-space>
          <a-table
            :data="beautyTable"
            :loading="beautyLoading"
            row-key="id"
            :pagination="{ pageSize: 20 }"
            :bordered="{ cell: true }"
            style="margin-top: 12px"
          >
            <template #columns>
              <a-table-column title="ID" data-index="id" align="center" :width="60" />
              <a-table-column title="类型" align="center" :width="70">
                <template #cell="{ record }">
                  <a-tag :color="beautyTypeColor(record.type)">{{ beautyTypeName(record.type) }}</a-tag>
                </template>
              </a-table-column>
              <a-table-column title="外观ID" data-index="itemId" align="center" :width="100" />
              <a-table-column title="名称" data-index="itemName" align="center" :width="160" />
              <a-table-column title="性别" align="center" :width="70">
                <template #cell="{ record }">
                  {{ record.gender === 0 ? '男' : record.gender === 1 ? '女' : '通用' }}
                </template>
              </a-table-column>
              <a-table-column title="支付" align="center" :width="140">
                <template #cell="{ record }">
                  <span v-if="record.priceType === 2">{{ record.payItem }} x{{ record.payQty }}</span>
                  <span v-else-if="record.priceType === 1">点券</span>
                  <span v-else>NX</span>
                </template>
              </a-table-column>
              <a-table-column title="排序" data-index="sortOrder" align="center" :width="70" />
              <a-table-column title="上架" align="center" :width="70">
                <template #cell="{ record }">
                  <a-tag v-if="record.onSale" color="green">上架</a-tag>
                  <a-tag v-else color="red">下架</a-tag>
                </template>
              </a-table-column>
              <a-table-column title="操作" align="center" :width="160">
                <template #cell="{ record }">
                  <a-button type="text" size="mini" @click="showBeautyForm(record)">编辑</a-button>
                  <a-popconfirm content="确认删除?" @ok="removeBeauty(record)">
                    <a-button type="text" size="mini" status="danger">删除</a-button>
                  </a-popconfirm>
                </template>
              </a-table-column>
            </template>
          </a-table>
        </a-tab-pane>

        <a-tab-pane key="damageskin" title="伤害皮肤">
          <a-space wrap class="toolbar">
            <a-button type="primary" @click="showDamageSkinForm(null)">新增伤害皮肤</a-button>
            <a-button @click="loadDamageSkin">刷新</a-button>
            <span class="tip">伤害皮肤固定显示于游戏内「幻化功能 → 伤害皮肤」子分类（tab=99/cat=1）；ID 来自 Effect/DamageSkin.img（如 208/232/299），名称需手动录入。</span>
          </a-space>
          <a-table
            :data="damageSkinTable"
            :loading="damageSkinLoading"
            row-key="id"
            :pagination="{ pageSize: 20 }"
            :bordered="{ cell: true }"
            style="margin-top: 12px"
          >
            <template #columns>
              <a-table-column title="ID" data-index="id" align="center" :width="60" />
              <a-table-column title="皮肤ID" data-index="itemId" align="center" :width="100" />
              <a-table-column title="名称" data-index="itemName" align="center" :width="160" />
              <a-table-column title="性别" align="center" :width="70">
                <template #cell="{ record }">
                  {{ record.gender === 0 ? '男' : record.gender === 1 ? '女' : '通用' }}
                </template>
              </a-table-column>
              <a-table-column title="支付" align="center" :width="140">
                <template #cell="{ record }">
                  <span v-if="record.priceType === 2">{{ record.payItem }} x{{ record.payQty }}</span>
                  <span v-else-if="record.priceType === 1">点券</span>
                  <span v-else>NX</span>
                </template>
              </a-table-column>
              <a-table-column title="排序" data-index="sortOrder" align="center" :width="70" />
              <a-table-column title="上架" align="center" :width="70">
                <template #cell="{ record }">
                  <a-tag v-if="record.onSale" color="green">上架</a-tag>
                  <a-tag v-else color="red">下架</a-tag>
                </template>
              </a-table-column>
              <a-table-column title="操作" align="center" :width="160">
                <template #cell="{ record }">
                  <a-button type="text" size="mini" @click="showDamageSkinForm(record)">编辑</a-button>
                  <a-popconfirm content="确认删除?" @ok="removeDamageSkin(record)">
                    <a-button type="text" size="mini" status="danger">删除</a-button>
                  </a-popconfirm>
                </template>
              </a-table-column>
            </template>
          </a-table>
        </a-tab-pane>
      </a-tabs>
    </a-card>

    <!-- 商品编辑弹窗 -->
    <a-modal
      v-model:visible="itemFormVisible"
      :ok-loading="itemFormLoading"
      :on-before-ok="handleItemBeforeOk"
      title="商品编辑"
      :width="640"
    >
      <a-form :model="itemForm" layout="vertical">
        <a-form-item label="一级分类">
          <a-select v-model="itemForm.tab" :options="topTabOptions" @change="onFormTopTabChange" />
        </a-form-item>
        <a-form-item label="二级分类">
          <a-select v-model="itemForm.cat" :options="subCatOptions" />
        </a-form-item>
        <a-form-item label="物品ID（输入ID或名称搜索选择）">
          <a-select
            v-model="itemForm.itemId"
            :options="itemOptions"
            allow-search
            :filter-option="false"
            placeholder="输入物品ID或名称搜索（已上架物品不可选）"
            @search="onItemSearch"
            @change="onItemPicked"
          >
            <template #option="{ data }">
              <div class="item-opt">
                <span class="io-id">{{ data.raw.id }}</span>
                <span class="io-part">{{ data.raw.part }}</span>
                <span class="io-cat">{{ data.raw.category }}</span>
                <span class="io-name">{{ data.raw.name }}</span>
              </div>
            </template>
          </a-select>
        </a-form-item>
        <a-form-item label="名称">
          <a-input :model-value="itemForm.itemName" disabled placeholder="根据物品ID自动匹配" />
        </a-form-item>
        <a-form-item label="售价"><a-input-number v-model="itemForm.price" style="width: 100%" /></a-form-item>
        <a-form-item label="数量"><a-input-number v-model="itemForm.count" style="width: 100%" /></a-form-item>
        <a-form-item label="有效期(天)"><a-input-number v-model="itemForm.period" style="width: 100%" /></a-form-item>
        <a-form-item label="性别">
          <a-select v-model="itemForm.gender">
            <a-option :value="0">男</a-option>
            <a-option :value="1">女</a-option>
            <a-option :value="2">通用</a-option>
          </a-select>
        </a-form-item>
        <a-form-item label="支付类型">
          <a-select v-model="itemForm.priceType">
            <a-option :value="0">点券</a-option>
            <a-option :value="1">抵用券</a-option>
            <a-option :value="2">指定道具</a-option>
          </a-select>
        </a-form-item>
        <a-form-item v-if="itemForm.priceType === 2" label="支付道具ID">
          <a-input-number v-model="itemForm.payItem" style="width: 100%" />
        </a-form-item>
        <a-form-item v-if="itemForm.priceType === 2" label="支付道具数量">
          <a-input-number v-model="itemForm.payQty" style="width: 100%" />
        </a-form-item>
        <a-form-item label="排序"><a-input-number v-model="itemForm.sortOrder" style="width: 100%" /></a-form-item>
        <a-form-item label="状态">
          <a-switch v-model="itemForm.enabled" :checked-value="1" :unchecked-value="0" />
        </a-form-item>
        <a-form-item label="备注"><a-input v-model="itemForm.remark" /></a-form-item>
      </a-form>
    </a-modal>

    <!-- 动漫皮肤编辑弹窗 -->
    <a-modal
      v-model:visible="animeFormVisible"
      :ok-loading="animeFormLoading"
      :on-before-ok="handleAnimeBeforeOk"
      title="动漫皮肤编辑"
      :width="560"
    >
      <a-form :model="animeForm" layout="vertical">
        <a-form-item label="物品ID（输入ID或名称搜索选择）">
          <a-select
            v-model="animeForm.itemId"
            :options="animeItemOptions"
            allow-search
            :filter-option="false"
            placeholder="输入物品ID或名称搜索（已上架物品不可选）"
            @search="onAnimeItemSearch"
            @change="onAnimeItemPicked"
          >
            <template #option="{ data }">
              <div class="item-opt">
                <span class="io-id">{{ data.raw.id }}</span>
                <span class="io-part">{{ data.raw.part }}</span>
                <span class="io-cat">{{ data.raw.category }}</span>
                <span class="io-name">{{ data.raw.name }}</span>
              </div>
            </template>
          </a-select>
        </a-form-item>
        <a-form-item label="名称">
          <a-input :model-value="animeForm.itemName" disabled placeholder="根据物品ID自动匹配" />
        </a-form-item>
        <a-form-item label="排序"><a-input-number v-model="animeForm.sortOrder" style="width: 100%" /></a-form-item>
        <a-form-item label="上架">
          <a-switch v-model="animeForm.onSale" :checked-value="1" :unchecked-value="0" />
        </a-form-item>
        <a-form-item label="备注"><a-input v-model="animeForm.remark" /></a-form-item>
      </a-form>
    </a-modal>

    <!-- 美发外观编辑弹窗 -->
    <a-modal
      v-model:visible="beautyFormVisible"
      :ok-loading="beautyFormLoading"
      :on-before-ok="handleBeautyBeforeOk"
      title="美发外观编辑"
      :width="560"
    >
      <a-form :model="beautyForm" layout="vertical">
        <a-form-item label="类型">
          <a-radio-group v-model="beautyForm.type">
            <a-radio :value="0">发型</a-radio>
            <a-radio :value="1">脸型</a-radio>
            <a-radio :value="2">肤色</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item label="外观ID（发型30000000/31000000、脸型20000000/21000000、肤色0~3）">
          <a-input-number v-model="beautyForm.itemId" style="width: 100%" :min="0" />
        </a-form-item>
        <a-form-item label="名称（手动录入，如“波波头”）">
          <a-input v-model="beautyForm.itemName" />
        </a-form-item>
        <a-form-item label="性别">
          <a-radio-group v-model="beautyForm.gender">
            <a-radio :value="0">男</a-radio>
            <a-radio :value="1">女</a-radio>
            <a-radio :value="2">通用</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item label="支付方式">
          <a-radio-group v-model="beautyForm.priceType">
            <a-radio :value="0">点券</a-radio>
            <a-radio :value="1">抵用券</a-radio>
            <a-radio :value="2">指定道具</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item v-if="beautyForm.priceType === 2" label="消耗道具ID / 数量">
          <a-space>
            <a-input-number v-model="beautyForm.payItem" placeholder="道具ID（如4300020）" style="width: 200px" :min="0" />
            <a-input-number v-model="beautyForm.payQty" placeholder="数量" style="width: 100px" :min="1" />
          </a-space>
        </a-form-item>
        <a-form-item label="排序"><a-input-number v-model="beautyForm.sortOrder" style="width: 100%" /></a-form-item>
        <a-form-item label="上架">
          <a-switch v-model="beautyForm.onSale" :checked-value="1" :unchecked-value="0" />
        </a-form-item>
        <a-form-item label="备注"><a-input v-model="beautyForm.remark" /></a-form-item>
      </a-form>
    </a-modal>

    <!-- 伤害皮肤编辑弹窗 -->
    <a-modal
      v-model:visible="damageSkinFormVisible"
      :ok-loading="damageSkinFormLoading"
      :on-before-ok="handleDamageSkinBeforeOk"
      title="伤害皮肤编辑"
      :width="560"
    >
      <a-form :model="damageSkinForm" layout="vertical">
        <a-form-item label="皮肤ID（DamageSkin.img，如 208/232/299）">
          <a-input-number v-model="damageSkinForm.itemId" style="width: 100%" :min="0" />
        </a-form-item>
        <a-form-item label="名称（手动录入，伤害皮肤不在物品库无法自动匹配）">
          <a-input v-model="damageSkinForm.itemName" />
        </a-form-item>
        <a-form-item label="性别">
          <a-radio-group v-model="damageSkinForm.gender">
            <a-radio :value="0">男</a-radio>
            <a-radio :value="1">女</a-radio>
            <a-radio :value="2">通用</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item label="支付方式">
          <a-radio-group v-model="damageSkinForm.priceType">
            <a-radio :value="0">NX点券</a-radio>
            <a-radio :value="1">抵用券</a-radio>
            <a-radio :value="2">指定道具</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item v-if="damageSkinForm.priceType === 2" label="消耗道具ID / 数量">
          <a-space>
            <a-input-number v-model="damageSkinForm.payItem" placeholder="道具ID（如4300020）" style="width: 200px" :min="0" />
            <a-input-number v-model="damageSkinForm.payQty" placeholder="数量" style="width: 100px" :min="1" />
          </a-space>
        </a-form-item>
        <a-form-item label="排序"><a-input-number v-model="damageSkinForm.sortOrder" style="width: 100%" /></a-form-item>
        <a-form-item label="上架">
          <a-switch v-model="damageSkinForm.onSale" :checked-value="1" :unchecked-value="0" />
        </a-form-item>
        <a-form-item label="备注"><a-input v-model="damageSkinForm.remark" /></a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script lang="ts" setup>
  import { computed, reactive, ref } from 'vue';
  import useLoading from '@/hooks/loading';
  import {
    animeItemState,
    beautyItemState,
    createAnime,
    createBeauty,
    createDamageSkin,
    createWindowItem,
    damageSkinItemState,
    deleteAnime,
    deleteBeauty,
    deleteDamageSkin,
    deleteWindowItem,
    getAnimeList,
    getBeautyList,
    getDamageSkinList,
    getWindowItems,
    reloadWindowItems,
    updateAnime,
    updateBeauty,
    updateDamageSkin,
    updateWindowItem,
    windowItemState,
  } from '@/api/cashShop';
  import { ItemSearchState, searchItems } from '@/api/dailyCheckin';
  import { getIconUrl } from '@/utils/mapleStoryAPI';
  import { Message } from '@arco-design/web-vue';

  // ===== 分类映射（与客户端 cashshopwnd.cpp 的 kTabs/kCats 一致）=====
  const topTabs: { id: number; name: string }[] = [
    { id: 2, name: '装备' },
    { id: 3, name: '消耗' },
    { id: 5, name: '设置' },
    { id: 6, name: '宠物' },
    { id: 7, name: '活动' },
    { id: 99, name: '幻化功能' },
  ];
  const TAB_CATS: Record<number, { cat: number; name: string }[]> = {
    2: [
      { cat: 0, name: '帽子' },
      { cat: 1, name: '脸饰' },
      { cat: 2, name: '眼镜' },
      { cat: 3, name: '套服' },
      { cat: 4, name: '上衣' },
      { cat: 5, name: '裤裙' },
      { cat: 6, name: '鞋子' },
      { cat: 7, name: '手套' },
      { cat: 8, name: '武器' },
      { cat: 9, name: '戒指' },
      { cat: 11, name: '披风' },
    ],
    3: [
      { cat: 1, name: '美发会员卡' },
      { cat: 2, name: '天气' },
    ],
    5: [
      { cat: 0, name: '经验卡' },
      { cat: 1, name: '商店执照' },
      { cat: 2, name: '杂项' },
      { cat: 3, name: '整形会员卡' },
      { cat: 4, name: '婚礼' },
      { cat: 5, name: '效果' },
      { cat: 6, name: '项圈' },
    ],
    6: [
      { cat: 0, name: '宠物' },
      { cat: 1, name: '宠物装备' },
      { cat: 2, name: '宠物道具' },
    ],
    7: [{ cat: 0, name: '背包' }],
    99: [
      { cat: 0, name: '动漫皮肤' },
      { cat: 1, name: '伤害皮肤' },
    ],
  };
  const PRICE_TYPE_LABEL: Record<number, string> = { 0: '点券', 1: '抵用券', 2: '指定道具' };
  const PRICE_TYPE_COLOR: Record<number, string> = { 0: 'arcoblue', 1: 'purple', 2: 'orange' };

  const topTab = ref<number>(2);
  const subCat = ref<number>(0);
  const subCats = computed(() => TAB_CATS[topTab.value] ?? []);
  const onTopTabChange = (key: string | number) => {
    topTab.value = Number(key);
    const cats = TAB_CATS[topTab.value] ?? [];
    subCat.value = cats.length ? cats[0].cat : -1;
  };
  const onSubCatChange = (key: string | number) => {
    subCat.value = Number(key);
  };

  const hideImg = (e: Event) => {
    const el = e.target as HTMLImageElement | null;
    if (el) el.style.display = 'none';
  };

  // ===== 商品货架 =====
  const { loading: itemLoading, setLoading: setItemLoading } = useLoading(false);
  const allItems = ref<windowItemState[]>([]);
  const itemTable = ref<windowItemState[]>([]);
  const itemSearch = reactive<{ itemId?: number }>({ itemId: undefined });
  // 已上架的 itemId 集合（搜索选择时排除，避免重复上架）
  const itemOnSaleIds = ref<Set<number>>(new Set());

  const currentItems = computed(() =>
    itemTable.value.filter((it) => it.tab === topTab.value && it.cat === subCat.value)
  );

  const loadItems = async () => {
    setItemLoading(true);
    try {
      const { data } = await getWindowItems();
      allItems.value = data as windowItemState[];
      itemOnSaleIds.value = new Set(allItems.value.map((it) => it.itemId));
      applySearch();
    } finally {
      setItemLoading(false);
    }
  };

  const applySearch = () => {
    let list = allItems.value;
    const searching = itemSearch.itemId !== undefined && itemSearch.itemId !== null;
    if (searching) {
      list = list.filter((it) => it.itemId === itemSearch.itemId);
    }
    itemTable.value = list;
    // 仅在明确搜索时定位到对应分类，避免刷新/清空时重置用户当前所在的分类 tab
    if (searching && list.length > 0) {
      topTab.value = list[0].tab;
      subCat.value = list[0].cat;
    }
  };

  const reloadItems = async () => {
    await reloadWindowItems();
    Message.success('已刷新客户端缓存');
    await loadItems();
  };

  const itemFormVisible = ref(false);
  const itemFormLoading = ref(false);
  const itemEditId = ref<number | null>(null);
  const itemForm = ref<windowItemState>({ tab: 2, cat: 0, itemId: 0, price: 0, count: 1, period: 0, gender: 2, priceType: 0, payItem: 0, payQty: 0, sortOrder: 0, enabled: 1, remark: '' });
  const itemOptions = ref<any[]>([]);

  const topTabOptions = computed(() => topTabs.map((t) => ({ value: t.id, label: t.name })));
  const subCatOptions = computed(() =>
    (TAB_CATS[itemForm.value.tab] ?? []).map((c) => ({ value: c.cat, label: c.name }))
  );

  const showItemForm = (row: windowItemState | null) => {
    itemOptions.value = [];
    if (row) {
      itemEditId.value = row.id ?? null;
      itemForm.value = { ...row, enabled: row.enabled ?? 1 };
      topTab.value = row.tab;
      subCat.value = row.cat;
    } else {
      itemEditId.value = null;
      itemForm.value = { tab: topTab.value, cat: subCat.value, itemId: 0, price: 0, count: 1, period: 0, gender: 2, priceType: 0, payItem: 0, payQty: 0, sortOrder: 0, enabled: 1, remark: '' };
    }
    itemFormVisible.value = true;
  };

  const onFormTopTabChange = (key: number) => {
    itemForm.value.tab = key;
    const cats = TAB_CATS[key] ?? [];
    itemForm.value.cat = cats.length ? cats[0].cat : -1;
  };

  let itemSearchTimer: number | undefined;
  const onItemSearch = (keyword: string) => {
    if (itemSearchTimer) window.clearTimeout(itemSearchTimer);
    const kw = keyword;
    itemSearchTimer = window.setTimeout(() => void doItemSearch(kw), 250);
  };

  const doItemSearch = async (keyword: string) => {
    if (!keyword || !keyword.trim()) {
      itemOptions.value = [];
      return;
    }
    try {
      const { data } = await searchItems(keyword, 50);
      const exclude = new Set(itemOnSaleIds.value);
      // 编辑场景允许选回当前行自身
      if (itemEditId.value != null && itemForm.value.itemId) exclude.delete(itemForm.value.itemId);
      const list = ((data as ItemSearchState[]) || []).filter((it) => it.id != null && !exclude.has(it.id));
      itemOptions.value = list.map((it) => ({ value: it.id, label: String(it.id), raw: it }));
    } catch {
      itemOptions.value = [];
    }
  };

  const onItemPicked = (val: number | string) => {
    const info = itemOptions.value.find((o) => o.value === Number(val))?.raw as ItemSearchState | undefined;
    if (info) {
      itemForm.value.itemId = Number(info.id);
      itemForm.value.itemName = info.name ?? '';
    }
  };

  const handleItemBeforeOk = async () => {
    if (itemForm.value.itemId == null || itemForm.value.itemId <= 0) {
      Message.error('请先通过搜索选择物品');
      return false;
    }
    itemFormLoading.value = true;
    try {
      if (itemEditId.value !== null) {
        await updateWindowItem(itemEditId.value, itemForm.value);
      } else {
        await createWindowItem(itemForm.value);
      }
      Message.success('保存成功');
      itemFormVisible.value = false;
      await loadItems();
    } finally {
      itemFormLoading.value = false;
    }
  };

  const removeItem = async (row: windowItemState) => {
    if (row.id === undefined) return;
    await deleteWindowItem(row.id);
    Message.success('删除成功');
    await loadItems();
  };

  // ===== 动漫皮肤 =====
  const { loading: animeLoading, setLoading: setAnimeLoading } = useLoading(false);
  const animeTable = ref<animeItemState[]>([]);
  const animeOnSaleIds = ref<Set<number>>(new Set());

  const loadAnime = async () => {
    setAnimeLoading(true);
    try {
      const { data } = await getAnimeList();
      animeTable.value = data as animeItemState[];
      animeOnSaleIds.value = new Set(animeTable.value.map((it) => it.itemId));
    } finally {
      setAnimeLoading(false);
    }
  };

  const animeFormVisible = ref(false);
  const animeFormLoading = ref(false);
  const animeForm = ref<animeItemState>({ itemId: 0, itemName: '', sortOrder: 0, onSale: 1, remark: '' });
  const animeEditId = ref<number | null>(null);
  const animeItemOptions = ref<any[]>([]);

  // ===== 美发外观（发型/脸型/肤色）=====
  const { loading: beautyLoading, setLoading: setBeautyLoading } = useLoading(false);
  const beautyTable = ref<beautyItemState[]>([]);
  const beautyFormVisible = ref(false);
  const beautyFormLoading = ref(false);
  const beautyForm = ref<beautyItemState>({
    itemId: 0, type: 0, itemName: '', priceType: 2, payItem: 0, payQty: 1, gender: 2, sortOrder: 0, onSale: 1, remark: '',
  });
  const beautyEditId = ref<number | null>(null);

  const beautyTypeName = (t: number) => (t === 1 ? '脸型' : t === 2 ? '肤色' : '发型');
  const beautyTypeColor = (t: number) => (t === 1 ? 'blue' : t === 2 ? 'green' : 'orange');

  const loadBeauty = async () => {
    setBeautyLoading(true);
    try {
      const { data } = await getBeautyList();
      beautyTable.value = (data as any[]) ?? [];
    } finally {
      setBeautyLoading(false);
    }
  };

  const showBeautyForm = (row: beautyItemState | null) => {
    if (row) {
      beautyEditId.value = row.id ?? null;
      beautyForm.value = {
        itemId: row.itemId,
        type: row.type ?? 0,
        itemName: row.itemName ?? '',
        priceType: row.priceType ?? 2,
        payItem: row.payItem ?? 0,
        payQty: row.payQty ?? 1,
        gender: row.gender ?? 2,
        sortOrder: row.sortOrder ?? 0,
        onSale: row.onSale ?? 1,
        remark: row.remark ?? '',
      };
    } else {
      beautyEditId.value = null;
      beautyForm.value = {
        itemId: 0, type: 0, itemName: '', priceType: 2, payItem: 0, payQty: 1, gender: 2, sortOrder: 0, onSale: 1, remark: '',
      };
    }
    beautyFormVisible.value = true;
  };

  const handleBeautyBeforeOk = async () => {
    if (!beautyForm.value.itemName) {
      Message.warning('请填写名称');
      return false;
    }
    beautyFormLoading.value = true;
    try {
      if (beautyEditId.value != null) {
        await updateBeauty(beautyEditId.value, beautyForm.value);
      } else {
        await createBeauty(beautyForm.value);
      }
      Message.success('保存成功');
      await loadBeauty();
      return true;
    } catch (e: any) {
      Message.error(e?.message || '保存失败');
      return false;
    } finally {
      beautyFormLoading.value = false;
    }
  };

  const removeBeauty = async (row: beautyItemState) => {
    if (!row.id) return;
    try {
      await deleteBeauty(row.id);
      Message.success('删除成功');
      await loadBeauty();
    } catch (e: any) {
      Message.error(e?.message || '删除失败');
    }
  };

  const showAnimeForm = (row: animeItemState | null) => {
    animeItemOptions.value = [];
    if (row) {
      animeEditId.value = row.id ?? null;
      animeForm.value = { ...row, onSale: row.onSale ?? 1 };
    } else {
      animeEditId.value = null;
      animeForm.value = { itemId: 0, itemName: '', sortOrder: 0, onSale: 1, remark: '' };
    }
    animeFormVisible.value = true;
  };

  let animeSearchTimer: number | undefined;
  const onAnimeItemSearch = (keyword: string) => {
    if (animeSearchTimer) window.clearTimeout(animeSearchTimer);
    const kw = keyword;
    animeSearchTimer = window.setTimeout(() => void doAnimeItemSearch(kw), 250);
  };

  const doAnimeItemSearch = async (keyword: string) => {
    if (!keyword || !keyword.trim()) {
      animeItemOptions.value = [];
      return;
    }
    try {
      const { data } = await searchItems(keyword, 50);
      const exclude = new Set(animeOnSaleIds.value);
      if (animeEditId.value != null && animeForm.value.itemId) exclude.delete(animeForm.value.itemId);
      const list = ((data as ItemSearchState[]) || []).filter((it) => it.id != null && !exclude.has(it.id));
      animeItemOptions.value = list.map((it) => ({ value: it.id, label: String(it.id), raw: it }));
    } catch {
      animeItemOptions.value = [];
    }
  };

  const onAnimeItemPicked = (val: number | string) => {
    const info = animeItemOptions.value.find((o) => o.value === Number(val))?.raw as ItemSearchState | undefined;
    if (info) {
      animeForm.value.itemId = Number(info.id);
      animeForm.value.itemName = info.name ?? '';
    }
  };

  const handleAnimeBeforeOk = async () => {
    if (animeForm.value.itemId == null || animeForm.value.itemId <= 0) {
      Message.error('请先通过搜索选择物品');
      return false;
    }
    animeFormLoading.value = true;
    try {
      if (animeEditId.value !== null) {
        await updateAnime(animeEditId.value, animeForm.value);
      } else {
        await createAnime(animeForm.value);
      }
      Message.success('保存成功');
      animeFormVisible.value = false;
      await loadAnime();
    } finally {
      animeFormLoading.value = false;
    }
  };

  const removeAnime = async (row: animeItemState) => {
    if (row.id === undefined) return;
    await deleteAnime(row.id);
    Message.success('删除成功');
    await loadAnime();
  };

  // ===== 伤害皮肤（商城 tab=99 / cat=1）=====
  const { loading: damageSkinLoading, setLoading: setDamageSkinLoading } = useLoading(false);
  const damageSkinTable = ref<damageSkinItemState[]>([]);
  const damageSkinFormVisible = ref(false);
  const damageSkinFormLoading = ref(false);
  const damageSkinForm = ref<damageSkinItemState>({
    itemId: 0, itemName: '', priceType: 2, payItem: 4300020, payQty: 1, gender: 2, sortOrder: 0, onSale: 1, remark: '',
  });
  const damageSkinEditId = ref<number | null>(null);

  const loadDamageSkin = async () => {
    setDamageSkinLoading(true);
    try {
      const { data } = await getDamageSkinList();
      damageSkinTable.value = (data as damageSkinItemState[]) ?? [];
    } finally {
      setDamageSkinLoading(false);
    }
  };

  const showDamageSkinForm = (row: damageSkinItemState | null) => {
    if (row) {
      damageSkinEditId.value = row.id ?? null;
      damageSkinForm.value = {
        itemId: row.itemId,
        itemName: row.itemName ?? '',
        priceType: row.priceType ?? 0,
        payItem: row.payItem ?? 0,
        payQty: row.payQty ?? 1,
        gender: row.gender ?? 2,
        sortOrder: row.sortOrder ?? 0,
        onSale: row.onSale ?? 1,
        remark: row.remark ?? '',
      };
    } else {
      damageSkinEditId.value = null;
      damageSkinForm.value = {
        itemId: 0, itemName: '', priceType: 2, payItem: 4300020, payQty: 1, gender: 2, sortOrder: 0, onSale: 1, remark: '',
      };
    }
    damageSkinFormVisible.value = true;
  };

  const handleDamageSkinBeforeOk = async () => {
    if (damageSkinForm.value.itemId == null || damageSkinForm.value.itemId <= 0) {
      Message.error('请填写皮肤ID');
      return false;
    }
    damageSkinFormLoading.value = true;
    try {
      if (damageSkinEditId.value !== null) {
        await updateDamageSkin(damageSkinEditId.value, damageSkinForm.value);
      } else {
        await createDamageSkin(damageSkinForm.value);
      }
      Message.success('保存成功');
      damageSkinFormVisible.value = false;
      await loadDamageSkin();
      return true;
    } catch (e: any) {
      Message.error(e?.message || '保存失败');
      return false;
    } finally {
      damageSkinFormLoading.value = false;
    }
  };

  const removeDamageSkin = async (row: damageSkinItemState) => {
    if (row.id === undefined) return;
    try {
      await deleteDamageSkin(row.id);
      Message.success('删除成功');
      await loadDamageSkin();
    } catch (e: any) {
      Message.error(e?.message || '删除失败');
    }
  };

  loadItems();
  loadAnime();
  loadBeauty();
  loadDamageSkin();
</script>

<script lang="ts">
  export default {
    name: 'WindowCashShop',
  };
</script>

<style scoped lang="less">
  .toolbar {
    margin-bottom: 4px;
  }
  .tip {
    color: var(--color-text-3);
    font-size: 12px;
  }
  .top-tabs {
    margin-top: 8px;
  }
  .sub-tabs {
    margin-top: 4px;
  }
  .cell-icon {
    width: 32px;
    height: 32px;
    object-fit: contain;
    vertical-align: middle;
  }
  .item-opt {
    display: flex;
    gap: 12px;
    align-items: center;
    .io-id {
      width: 90px;
      font-weight: 600;
      color: var(--color-text-1);
    }
    .io-part {
      width: 70px;
      color: rgb(var(--primary-6));
    }
    .io-cat {
      width: 60px;
      color: var(--color-text-3);
    }
    .io-name {
      flex: 1;
      text-align: left;
    }
  }
</style>
