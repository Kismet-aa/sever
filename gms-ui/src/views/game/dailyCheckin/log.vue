<template>
  <a-card title="领取日志" class="general-card">
    <a-space class="log-toolbar" style="width: 100%" justify="space-between">
      <a-statistic title="领取总数" :value="total" :loading="loading" />
      <a-button type="primary" status="warning" @click="openCopy">
        往期配置一键复用
      </a-button>
    </a-space>

    <a-form :model="query" layout="inline" class="log-filter">
      <a-form-item label="角色ID">
        <a-input-number v-model="query.charId" :min="0" :precision="0" allow-clear />
      </a-form-item>
      <a-form-item label="角色名">
        <a-input v-model="query.charName" allow-clear placeholder="模糊匹配" />
      </a-form-item>
      <a-form-item label="领取时间">
        <a-range-picker v-model="timeRange" value-format="YYYY-MM-DD HH:mm:ss" />
      </a-form-item>
      <a-form-item>
        <a-button type="primary" @click="doSearch">查询</a-button>
        <a-button @click="doReset">重置</a-button>
      </a-form-item>
    </a-form>

    <a-table
      row-key="id"
      :loading="loading"
      :data="tableData"
      :pagination="pagination"
      :bordered="{ cell: true }"
      @page-change="onPageChange"
    >
      <template #columns>
        <a-table-column title="角色ID" data-index="charId" :width="110" align="center" />
        <a-table-column title="角色名" data-index="charName" :width="160" align="center" />
        <a-table-column title="IP" data-index="ip" :width="150" align="center" />
        <a-table-column title="天数" data-index="day" :width="90" align="center" />
        <a-table-column title="领取时间" :width="200" align="center">
          <template #cell="{ record }">
            <span>{{ formatTime(record.claimTime) }}</span>
          </template>
        </a-table-column>
      </template>
    </a-table>

    <a-modal
      v-model:visible="copyVisible"
      title="往期配置一键复用"
      :on-before-ok="confirmCopy"
      @cancel="closeCopy"
    >
      <a-alert type="warning" class="copy-warn">
        此操作会把「源周期」的 28 天奖励配置整体覆盖到「目标周期」，目标周期原有配置将被清除且不可恢复。
      </a-alert>
      <a-form :model="copyForm" layout="vertical" style="margin-top: 12px">
        <a-form-item label="源周期">
          <a-input-number v-model="copyForm.fromCycle" :min="1" :precision="0" :disabled="true" />
        </a-form-item>
        <a-form-item label="目标周期">
          <a-input-number v-model="copyForm.toCycle" :min="1" :precision="0" />
        </a-form-item>
        <a-form-item label="管理员密码">
          <a-input-password
            v-model="copyForm.password"
            placeholder="请输入后台管理员密码以确认操作"
          />
        </a-form-item>
        <a-form-item>
          <a-checkbox v-model="copyConfirmed">我已确认将覆盖目标周期配置</a-checkbox>
        </a-form-item>
      </a-form>
    </a-modal>
  </a-card>
</template>

<script setup lang="ts">
  import useLoading from '@/hooks/loading';
  import { reactive, ref } from 'vue';
  import {
    DailyCheckinLogState,
    DailyCheckinQueryState,
    copyCycle,
    countLogs,
    getLogs,
  } from '@/api/dailyCheckin';
  import { Message } from '@arco-design/web-vue';

  const { loading, setLoading } = useLoading(false);

  const query = reactive<DailyCheckinQueryState>({ page: 1, size: 20 });
  const timeRange = ref<string[]>([]);
  const tableData = ref<DailyCheckinLogState[]>([]);
  const total = ref<number>(0);
  const pagination = reactive({ current: 1, pageSize: 20, total: 0 });

  const toIso = (s?: string) => (s ? s.replace(' ', 'T') : undefined);
  const formatTime = (v?: string | number) => {
    if (!v) return '';
    const d = new Date(v);
    if (Number.isNaN(d.getTime())) return String(v);
    const pad = (n: number) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
  };

  const loadLogs = async () => {
    setLoading(true);
    try {
      const q: DailyCheckinQueryState = {
        ...query,
        startTime: toIso(timeRange.value?.[0]),
        endTime: toIso(timeRange.value?.[1]),
      };
      const res = await getLogs(q);
      const data = res.data as any;
      tableData.value = (data.records as DailyCheckinLogState[]) ?? [];
      pagination.current = data.pageNumber ?? 1;
      pagination.pageSize = data.pageSize ?? 20;
      pagination.total = data.totalRow ?? 0;
      const c = await countLogs(q);
      total.value = (c.data as number) ?? 0;
    } finally {
      setLoading(false);
    }
  };
  loadLogs();

  const doSearch = () => {
    query.page = 1;
    pagination.current = 1;
    loadLogs();
  };
  const doReset = () => {
    query.charId = undefined;
    query.charName = undefined;
    timeRange.value = [];
    doSearch();
  };
  const onPageChange = (p: { current: number; pageSize: number }) => {
    query.page = p.current;
    query.size = p.pageSize;
    loadLogs();
  };

  // ---- 往期配置一键复用（防误触）----
  const copyVisible = ref(false);
  const copyConfirmed = ref(false);
  const copyForm = reactive<{ fromCycle: number; toCycle?: number; password?: string }>({
    fromCycle: 1,
    toCycle: 2,
    password: undefined,
  });

  const openCopy = () => {
    copyConfirmed.value = false;
    copyForm.password = undefined;
    copyVisible.value = true;
  };
  const closeCopy = () => {
    copyVisible.value = false;
  };
  const confirmCopy = async () => {
    if (!copyForm.toCycle || copyForm.toCycle === copyForm.fromCycle) {
      Message.error('目标周期无效或与源周期相同');
      return false;
    }
    if (!copyForm.password) {
      Message.error('请输入管理员密码');
      return false;
    }
    if (!copyConfirmed.value) {
      Message.error('请勾选确认项');
      return false;
    }
    try {
      await copyCycle({ fromCycle: copyForm.fromCycle, toCycle: copyForm.toCycle, password: copyForm.password });
      Message.success('已复用配置');
      return true;
    } catch (e) {
      return false;
    }
  };
</script>

<style lang="less" scoped>
  .log-toolbar {
    margin-bottom: 12px;
  }
  .log-filter {
    margin-bottom: 12px;
  }
  .copy-warn {
    margin-bottom: 4px;
  }
</style>
