<template>
  <a-modal v-model:visible="visible" :width="1200" :footer="false">
    <template #title> {{ title }} </template>
    <a-row>
      <a-col>
        <a-space>
          <a-button type="primary" @click="insertClick">新建</a-button>
          <span class="tip">输入物品ID或名称可搜索补全；每行点「保存」生效，领取等级留 0 表示不限。</span>
        </a-space>
      </a-col>
    </a-row>
    <a-table
      row-key="id"
      :loading="loading"
      :data="tableData"
      column-resizable
      :pagination="false"
      :bordered="{ cell: true }"
    >
      <template #columns>
        <a-table-column title="#" data-index="index" align="center" :width="50" />
        <a-table-column title="ID" :width="80" align="center">
          <template #cell="{ record }">
            <span>{{ record.id < 0 ? '' : record.id }}</span>
          </template>
        </a-table-column>
        <a-table-column title="物品ID" :width="240" align="center">
          <template #cell="{ record }">
            <a-select
              v-model="record.itemId"
              :options="itemOptions"
              allow-search
              :filter-option="false"
              placeholder="输入ID或名称搜索"
              @search="onItemSearch"
              @change="(val) => onItemPicked(record, val)"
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
          </template>
        </a-table-column>
        <a-table-column title="图标" :width="64" align="center">
          <template #cell="{ record }">
            <img
              v-if="record.itemId"
              :src="getIconUrl('item', record.itemId)"
              class="cell-icon"
              alt=""
              @error="(e) => (e.target.style.display = 'none')"
            />
            <span v-else>-</span>
          </template>
        </a-table-column>
        <a-table-column title="名称" :width="240" align="center">
          <template #cell="{ record }">
            <span class="cell-name">{{ itemInfoMap[record.id as number]?.name || '-' }}</span>
          </template>
        </a-table-column>
        <a-table-column title="数量" :width="120" align="center">
          <template #cell="{ record }">
            <a-input-number v-model="record.quantity" :min="1" :precision="0" />
          </template>
        </a-table-column>
        <a-table-column title="过期天数" :width="130" align="center">
          <template #cell="{ record }">
            <a-input-number v-model="record.expireDays" :min="0" :precision="0" />
          </template>
        </a-table-column>
        <a-table-column title="领取等级" :width="120" align="center">
          <template #cell="{ record }">
            <a-input-number v-model="record.requireLevel" :min="0" :precision="0" />
          </template>
        </a-table-column>
        <a-table-column title="操作" :width="140" align="center">
          <template #cell="{ record }">
            <a-button size="mini" type="text" @click="saveClick(record)">保存</a-button>
            <a-popconfirm
              type="error"
              content="确定删除该物品吗？"
              position="left"
              @ok="deleteClick(record)"
            >
              <a-button size="mini" status="danger" type="text">删除</a-button>
            </a-popconfirm>
          </template>
        </a-table-column>
      </template>
    </a-table>
  </a-modal>
</template>

<script lang="ts" setup>
  import useLoading from '@/hooks/loading';
  import { ref } from 'vue';
  import {
    DailyCheckinGrantState,
    DailyCheckinRewardState,
    deleteGrant,
    getItemInfo,
    getGrants,
    getRewards,
    searchItems,
    updateGrant,
    updateReward,
  } from '@/api/dailyCheckin';
  import type { ItemSearchState } from '@/api/dailyCheckin';
  import { getIconUrl } from '@/utils/mapleStoryAPI';
  import { Message } from '@arco-design/web-vue';

  const emit = defineEmits(['saved']);

  const { setLoading, loading } = useLoading(false);
  const visible = ref<boolean>(false);
  const title = ref<string>('奖励明细');

  const curReward = ref<DailyCheckinRewardState>({});
  const initForm = (data: DailyCheckinRewardState) => {
    title.value = `第 ${data.day} 天 - 奖励明细`;
    curReward.value = { ...data };
    if (data.id) {
      loadData();
    } else {
      // 该天尚未配置：不查明细，直接给空列表，待用户保存道具时再建记录
      tableData.value = [];
    }
    visible.value = true;
  };
  defineExpose({ initForm });

  const tableData = ref<DailyCheckinGrantState[]>([]);
  const itemOptions = ref<any[]>([]);
  const itemInfoMap = ref<Record<number, ItemSearchState>>({});

  const fetchItemInfo = async (id: number): Promise<ItemSearchState | undefined> => {
    try {
      const { data } = await getItemInfo(id);
      return (data as ItemSearchState) ?? undefined;
    } catch {
      return undefined;
    }
  };

  let searchTimer: number | undefined;

  const onItemSearch = (keyword: string) => {
    if (searchTimer) {
      window.clearTimeout(searchTimer);
    }
    const kw = keyword;
    searchTimer = window.setTimeout(() => void doItemSearch(kw), 250);
  };

  const doItemSearch = async (keyword: string) => {
    if (!keyword || !keyword.trim()) {
      itemOptions.value = [];
      return;
    }
    try {
      const { data } = await searchItems(keyword, 50);
      itemOptions.value = ((data as ItemSearchState[]) || []).map((it) => ({
        value: it.id,
        label: String(it.id),
        raw: it,
      }));
    } catch {
      itemOptions.value = [];
    }
  };

  const onItemPicked = async (record: DailyCheckinGrantState, val: number) => {
    const info = await fetchItemInfo(val);
    if (info) itemInfoMap.value[record.id as number] = info;
  };

  const loadData = async () => {
    // 该天尚无 reward 记录时直接给空列表，避免按 reward_id=null 误查到全部天的明细
    if (!curReward.value.id) {
      tableData.value = [];
      return;
    }
    setLoading(true);
    try {
      const { data } = await getGrants(curReward.value);
      const rows = (data as any[]).map((obj: any, i: number) => ({
        ...obj,
        requireLevel: obj.requireLevel ?? 0,
        index: i + 1,
      }));
      await Promise.all(
        rows.map(async (r) => {
          if (r.itemId) {
            const info = await fetchItemInfo(r.itemId);
            if (info) itemInfoMap.value[r.id as number] = info;
          }
        })
      );
      tableData.value = rows;
    } finally {
      setLoading(false);
    }
  };

  const insertClick = () => {
    const tmpId = -Date.now();
    tableData.value.push({
      id: tmpId,
      rewardId: curReward.value.id,
      quantity: 1,
      expireDays: 0,
      itemId: undefined,
      requireLevel: 0,
      orderNum: tableData.value.length + 1,
    });
    tableData.value.forEach((r, i) => (r.index = i + 1));
  };

  const saveClick = async (data: DailyCheckinGrantState) => {
    if (data.itemId == null) {
      Message.error('物品ID不能为空');
      return;
    }
    setLoading(true);
    try {
      // 该天尚无奖励记录时，先创建一条记录，再保存道具明细。
      // 注意：响应拦截器返回的是完整 ResultBody，实体内含在 .data 一层，切勿再取 .data.data
      if (!curReward.value.id) {
        const r: any = await updateReward({ day: curReward.value.day, cycle: curReward.value.cycle ?? 1 });
        const saved = (r?.data) as DailyCheckinRewardState | undefined;
        if (saved && saved.id) {
          curReward.value.id = saved.id;
        } else {
          const g: any = await getRewards({});
          const rewards = (g?.data) as DailyCheckinRewardState[];
          const created = rewards?.find((x) => x.day === curReward.value.day);
          if (created && created.id) curReward.value.id = created.id;
        }
        data.rewardId = curReward.value.id;
      }
      const payload = { ...data };
      if (payload.id != null && payload.id < 0) delete payload.id;
      payload.requireLevel = payload.requireLevel ?? 0;
      // 把当天天数与周期带给后端：即便前端未能取到 rewardId，后端也能按 (day, cycle) 定位/创建记录，
      // 避免未配置的天（如第二天）保存时 reward_id 为空报错
      payload.day = curReward.value.day;
      payload.cycle = curReward.value.cycle ?? 1;
      await updateGrant(payload);
      Message.success('已保存');
      await loadData();
      emit('saved');
    } finally {
      setLoading(false);
    }
  };

  const deleteClick = async (data: DailyCheckinGrantState) => {
    if (data.id != null && data.id < 0) {
      tableData.value = tableData.value.filter((r) => r.id !== data.id);
      return;
    }
    setLoading(true);
    try {
      await deleteGrant(data);
      Message.success('已删除');
      await loadData();
    } finally {
      setLoading(false);
    }
  };
</script>

<script lang="ts">
  export default {
    name: 'DailyCheckinGrantForm',
  };
</script>

<style lang="less" scoped>
  .tip {
    color: var(--color-text-3);
    font-size: 12px;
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
  .cell-icon {
    width: 32px;
    height: 32px;
    object-fit: contain;
    vertical-align: middle;
  }
  .cell-name {
    display: inline-block;
    max-width: 220px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    vertical-align: middle;
  }
</style>
