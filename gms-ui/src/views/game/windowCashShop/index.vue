<template>
  <div class="container">
    <Breadcrumb />
    <a-card class="general-card" title="窗口化商城管理">
      <a-tabs type="card-gutter" :default-active-key="'items'">
        <a-tab-pane key="items" title="商品货架">
          <a-space wrap>
            <a-button type="primary" @click="showItemForm(null)">新增商品</a-button>
            <a-button @click="reloadItems">刷新缓存</a-button>
            <a-input-number v-model="itemSearch.itemId" placeholder="物品ID" allow-clear />
            <a-button @click="loadItems">搜索</a-button>
          </a-space>
          <a-table
            :data="itemTable"
            :loading="itemLoading"
            row-key="id"
            :pagination="{ pageSize: 20 }"
            :scroll="{ x: 1600 }"
            :bordered="{ cell: true }"
            style="margin-top: 12px"
          >
            <template #columns>
              <a-table-column title="ID" data-index="id" align="center" :width="80" />
              <a-table-column title="一级分类" data-index="tab" align="center" :width="90" />
              <a-table-column title="二级分类" data-index="cat" align="center" :width="90" />
              <a-table-column title="物品ID" data-index="itemId" align="center" :width="100" />
              <a-table-column title="名称" data-index="itemName" align="center" :width="160" />
              <a-table-column title="售价" data-index="price" align="center" :width="80" />
              <a-table-column title="数量" data-index="count" align="center" :width="70" />
              <a-table-column title="有效期" data-index="period" align="center" :width="80">
                <template #cell="{ record }">{{ record.period }} 天</template>
              </a-table-column>
              <a-table-column title="性别" data-index="gender" align="center" :width="80">
                <template #cell="{ record }">
                  <a-tag v-if="record.gender === 0" color="blue">男</a-tag>
                  <a-tag v-else-if="record.gender === 1" color="red">女</a-tag>
                  <a-tag v-else color="green">通用</a-tag>
                </template>
              </a-table-column>
              <a-table-column title="支付类型" data-index="priceType" align="center" :width="110">
                <template #cell="{ record }">
                  <a-tag v-if="record.priceType === 0" color="arcoblue">NX预付</a-tag>
                  <a-tag v-else-if="record.priceType === 1" color="purple">点券</a-tag>
                  <a-tag v-else color="orange">道具</a-tag>
                </template>
              </a-table-column>
              <a-table-column title="支付道具" data-index="payItem" align="center" :width="90" />
              <a-table-column title="道具数量" data-index="payQty" align="center" :width="90" />
              <a-table-column title="状态" data-index="enabled" align="center" :width="90">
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

        <a-tab-pane key="anime" title="动漫皮肤白名单">
          <a-space wrap>
            <a-button type="primary" @click="showAnimeForm(null)">新增白名单</a-button>
            <a-button @click="loadAnime">刷新</a-button>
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
              <a-table-column title="物品ID" data-index="itemId" align="center" :width="100" />
              <a-table-column title="名称" data-index="itemName" align="center" :width="160" />
              <a-table-column title="排序" data-index="sortOrder" align="center" :width="80" />
              <a-table-column title="上架" data-index="onSale" align="center" :width="80">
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
      </a-tabs>
    </a-card>

    <!-- 商品编辑弹窗 -->
    <a-modal
      v-model:visible="itemFormVisible"
      :ok-loading="itemFormLoading"
      :on-before-ok="handleItemBeforeOk"
      title="商品编辑"
    >
      <a-form :model="itemForm">
        <a-form-item label="一级分类"><a-input-number v-model="itemForm.tab" /></a-form-item>
        <a-form-item label="二级分类"><a-input-number v-model="itemForm.cat" /></a-form-item>
        <a-form-item label="物品ID"><a-input-number v-model="itemForm.itemId" /></a-form-item>
        <a-form-item label="名称"><a-input v-model="itemForm.itemName" /></a-form-item>
        <a-form-item label="售价"><a-input-number v-model="itemForm.price" /></a-form-item>
        <a-form-item label="数量"><a-input-number v-model="itemForm.count" /></a-form-item>
        <a-form-item label="有效期(天)"><a-input-number v-model="itemForm.period" /></a-form-item>
        <a-form-item label="性别">
          <a-select v-model="itemForm.gender">
            <a-option :value="0">男</a-option>
            <a-option :value="1">女</a-option>
            <a-option :value="2">通用</a-option>
          </a-select>
        </a-form-item>
        <a-form-item label="支付类型">
          <a-select v-model="itemForm.priceType">
            <a-option :value="0">NX预付</a-option>
            <a-option :value="1">点券</a-option>
            <a-option :value="2">指定道具</a-option>
          </a-select>
        </a-form-item>
        <a-form-item label="支付道具ID"><a-input-number v-model="itemForm.payItem" :disabled="itemForm.priceType !== 2" /></a-form-item>
        <a-form-item label="支付道具数量"><a-input-number v-model="itemForm.payQty" :disabled="itemForm.priceType !== 2" /></a-form-item>
        <a-form-item label="排序"><a-input-number v-model="itemForm.sortOrder" /></a-form-item>
        <a-form-item label="状态">
          <a-switch v-model="itemForm.enabled" :checked-value="1" :unchecked-value="0" />
        </a-form-item>
        <a-form-item label="备注"><a-input v-model="itemForm.remark" /></a-form-item>
      </a-form>
    </a-modal>

    <!-- 动漫白名单编辑弹窗 -->
    <a-modal
      v-model:visible="animeFormVisible"
      :ok-loading="animeFormLoading"
      :on-before-ok="handleAnimeBeforeOk"
      title="动漫白名单编辑"
    >
      <a-form :model="animeForm">
        <a-form-item label="物品ID"><a-input-number v-model="animeForm.itemId" /></a-form-item>
        <a-form-item label="名称"><a-input v-model="animeForm.itemName" /></a-form-item>
        <a-form-item label="排序"><a-input-number v-model="animeForm.sortOrder" /></a-form-item>
        <a-form-item label="上架">
          <a-switch v-model="animeForm.onSale" :checked-value="1" :unchecked-value="0" />
        </a-form-item>
        <a-form-item label="备注"><a-input v-model="animeForm.remark" /></a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script lang="ts" setup>
  import { reactive, ref } from 'vue';
  import useLoading from '@/hooks/loading';
  import {
    animeItemState,
    createAnime,
    createWindowItem,
    deleteAnime,
    deleteWindowItem,
    getAnimeList,
    getWindowItems,
    reloadWindowItems,
    updateAnime,
    updateWindowItem,
    windowItemState,
  } from '@/api/cashShop';
  import { Message } from '@arco-design/web-vue';

  // ===== 商品货架 =====
  const { loading: itemLoading, setLoading: setItemLoading } = useLoading(false);
  const itemTable = ref<windowItemState[]>([]);
  const itemSearch = reactive<{ itemId?: number }>({ itemId: undefined });

  const loadItems = async () => {
    setItemLoading(true);
    try {
      const { data } = await getWindowItems();
      let list = data as windowItemState[];
      if (itemSearch.itemId !== undefined && itemSearch.itemId !== null) {
        list = list.filter((it) => it.itemId === itemSearch.itemId);
      }
      itemTable.value = list;
    } finally {
      setItemLoading(false);
    }
  };

  const reloadItems = async () => {
    await reloadWindowItems();
    Message.success('已刷新客户端缓存');
    await loadItems();
  };

  const itemFormVisible = ref(false);
  const itemFormLoading = ref(false);
  const itemForm = ref<windowItemState>({ tab: 2, cat: 0, itemId: 0, price: 0, count: 1, period: 0, gender: 2, priceType: 0, payItem: 0, payQty: 0, sortOrder: 0, enabled: 1, remark: '' });
  const itemEditId = ref<number | null>(null);

  const showItemForm = (row: windowItemState | null) => {
    if (row) {
      itemEditId.value = row.id ?? null;
      itemForm.value = { ...row, enabled: row.enabled ?? 1 };
    } else {
      itemEditId.value = null;
      itemForm.value = { tab: 2, cat: 0, itemId: 0, price: 0, count: 1, period: 0, gender: 2, priceType: 0, payItem: 0, payQty: 0, sortOrder: 0, enabled: 1, remark: '' };
    }
    itemFormVisible.value = true;
  };

  const handleItemBeforeOk = async () => {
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

  // ===== 动漫白名单 =====
  const { loading: animeLoading, setLoading: setAnimeLoading } = useLoading(false);
  const animeTable = ref<animeItemState[]>([]);

  const loadAnime = async () => {
    setAnimeLoading(true);
    try {
      const { data } = await getAnimeList();
      animeTable.value = data as animeItemState[];
    } finally {
      setAnimeLoading(false);
    }
  };

  const animeFormVisible = ref(false);
  const animeFormLoading = ref(false);
  const animeForm = ref<animeItemState>({ itemId: 0, itemName: '', sortOrder: 0, onSale: 1, remark: '' });
  const animeEditId = ref<number | null>(null);

  const showAnimeForm = (row: animeItemState | null) => {
    if (row) {
      animeEditId.value = row.id ?? null;
      animeForm.value = { ...row, onSale: row.onSale ?? 1 };
    } else {
      animeEditId.value = null;
      animeForm.value = { itemId: 0, itemName: '', sortOrder: 0, onSale: 1, remark: '' };
    }
    animeFormVisible.value = true;
  };

  const handleAnimeBeforeOk = async () => {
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

  loadItems();
  loadAnime();
</script>

<script lang="ts">
  export default {
    name: 'WindowCashShop',
  };
</script>

<style scoped lang="less"></style>
