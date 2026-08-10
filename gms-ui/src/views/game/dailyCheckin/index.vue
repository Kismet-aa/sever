<template>
  <div class="container">
    <Breadcrumb />
    <a-alert type="info" class="usage-alert" :show-icon="true">
      <template #title>使用说明</template>
      <ul class="usage-list">
        <li>每日签到按 <b>28 天为一周期</b> 循环配置奖励。</li>
        <li>
          「奖励配置」逐天展示金币、扩容栏位（只读）；点「奖励明细」可配置该天的
          <b>道具 / 数量 / 过期时间</b>，以及 <b>领取条件（最低等级）</b>，留 0 表示不限。
        </li>
        <li>该天在客户端显示的图标由<b>第一个道具自动生成</b>（无道具时显示空白），无需手动设置。</li>
        <li>点「<b>重置</b>」可将某天奖励整条清空回默认（主奖励归零 + 清空道具明细），保留该天记录、不删库；<b>重置后该天不再计入"已配置天数"</b>。</li>
        <li>所有修改保存后<b>实时生效</b>，无需重启服务。</li>
        <li>
          配置完<b>全部 28 天</b>奖励后，点击右上角「<b>上架 / 确认发布</b>」才会真正向玩家客户端推送签到面板；
          <b>未上架时玩家无法看到、也无法领取签到</b>。
        </li>
        <li>「领取日志」可查看玩家领取记录与统计，支持按角色筛选，并提供「往期配置一键复用」。</li>
      </ul>
    </a-alert>

    <a-card class="status-card" :bordered="false">
      <a-space size="medium">
        <a-tag :color="status.published ? 'green' : 'red'">
          {{ status.published ? '已上架' : '未上架' }}
        </a-tag>
        <span class="status-text">已配置奖励：{{ status.configuredDays ?? 0 }} / 28 天</span>
        <a-button
          v-if="!status.published"
          type="primary"
          :disabled="(status.configuredDays ?? 0) < 28"
          @click="openPublish"
        >
          上架 / 确认发布
        </a-button>
        <a-button v-else status="warning" :loading="publishing" @click="doUnpublish">
          下架
        </a-button>
        <a-tooltip v-if="(status.configuredDays ?? 0) < 28" content="请先在「奖励配置」中配齐全部 28 天奖励，才能上架">
          <icon-exclamation-circle />
        </a-tooltip>
      </a-space>
    </a-card>

    <a-tabs default-active-key="config" class="daily-tabs">
      <a-tab-pane key="config" title="奖励配置">
        <a-card class="general-card" :title="$t('menu.game.dailyCheckin')">
          <a-table
            row-key="day"
            :loading="loading"
            :data="tableData"
            column-resizable
            :pagination="false"
            :bordered="{ cell: true }"
          >
            <template #columns>
              <a-table-column
                :title="$t('dailyCheckin.list.column.day')"
                data-index="day"
                :width="80"
                align="center"
              />
              <a-table-column
                :title="$t('dailyCheckin.list.column.icon')"
                align="center"
                :width="90"
              >
                <template #cell="{ record }">
                  <img
                    v-if="record.iconItemId && !iconErrors.has(record.day)"
                    :src="getIconUrl('item', record.iconItemId)"
                    alt=""
                    @error="onIconError(record.day)"
                  />
                  <span v-else class="no-icon">?</span>
                </template>
              </a-table-column>
              <a-table-column
                :title="$t('dailyCheckin.list.column.mesos')"
                data-index="mesos"
                :width="100"
                align="center"
              />
              <a-table-column
                :title="$t('dailyCheckin.list.column.slot')"
                align="center"
                :width="140"
              >
                <template #cell="{ record }">
                  <span v-if="record.slotType && record.slotType > 0">
                    +{{ record.slotCount }} {{ slotTypeName(record.slotType) }}
                  </span>
                  <span v-else>-</span>
                </template>
              </a-table-column>
              <a-table-column
                :title="$t('dailyCheckin.list.column.comment')"
                data-index="comment"
                :width="200"
                align="center"
              />
              <a-table-column
                :title="$t('operation')"
                :width="160"
                align="center"
                fixed="right"
              >
                <template #cell="{ record }">
                  <a-button
                    size="mini"
                    type="text"
                    @click="showGrantClick(record)"
                  >
                    {{ $t('dailyCheckin.button.grant') }}
                  </a-button>
                  <a-popconfirm
                    v-if="record.id && record.grantCount > 0"
                    type="warning"
                    content="确认将该天奖励整条重置为默认（清空主奖励与道具明细）？"
                    position="left"
                    @ok="resetClick(record)"
                  >
                    <a-button size="mini" status="warning" type="text">
                      重置
                    </a-button>
                  </a-popconfirm>
                </template>
              </a-table-column>
            </template>
          </a-table>
        </a-card>
      </a-tab-pane>
      <a-tab-pane key="log" title="领取日志">
        <DailyCheckinLog />
      </a-tab-pane>
    </a-tabs>

    <DailyCheckinGrantForm ref="dailyCheckinGrantForm" @saved="loadData" />

    <a-modal
      v-model:visible="publishVisible"
      title="确认上架"
      :ok-loading="publishing"
      :on-before-ok="handlePublishOk"
      @cancel="publishVisible = false"
    >
      <a-alert type="warning">
        只有全部 28 天都配置了奖励才能上架；上架后将向客户端推送签到面板。此操作会影响所有玩家。
      </a-alert>
      <a-form :model="publishForm" style="margin-top: 12px">
        <a-form-item label="管理员密码" required>
          <a-input-password
            v-model="publishForm.password"
            placeholder="请输入管理员密码以确认"
            allow-clear
          />
        </a-form-item>
        <a-form-item>
          <a-checkbox v-model="publishForm.confirmed">
            我已确认全部 28 天奖励配置无误，并同意上架
          </a-checkbox>
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script lang="ts" setup>
  import useLoading from '@/hooks/loading';
  import { ref } from 'vue';
  import { useI18n } from 'vue-i18n';
  import {
    DailyCheckinRewardState,
    DailyCheckinStatusState,
    getRewards,
    getStatus,
    publish,
    resetReward,
    unpublish,
  } from '@/api/dailyCheckin';
  import { getIconUrl } from '@/utils/mapleStoryAPI';
  import { Message } from '@arco-design/web-vue';
  import DailyCheckinGrantForm from '@/views/game/dailyCheckin/reward.vue';
  import DailyCheckinLog from '@/views/game/dailyCheckin/log.vue';

  const { t } = useI18n();
  const CYCLE_DAYS = 28;

  const { loading, setLoading } = useLoading(false);
  const tableData = ref<DailyCheckinRewardState[]>([]);
  const status = ref<DailyCheckinStatusState>({ published: false, configuredDays: 0 });

  const loadData = async () => {
    setLoading(true);
    try {
      const res = await getRewards({});
      const configured = (res.data as DailyCheckinRewardState[]) ?? [];
      const map = new Map<number, DailyCheckinRewardState>();
      configured.forEach((r) => {
        if (r.day) map.set(r.day, r);
      });
      const rows: DailyCheckinRewardState[] = [];
      for (let d = 1; d <= CYCLE_DAYS; d += 1) {
        const c = map.get(d);
        if (c) {
          rows.push({ ...c });
        } else {
          rows.push({
            day: d,
            iconItemId: 0,
            mesos: 0,
            slotType: 0,
            slotCount: 0,
          });
        }
      }
      tableData.value = rows;
      await loadStatus();
    } finally {
      setLoading(false);
    }
  };

  const loadStatus = async () => {
    try {
      const res = await getStatus();
      status.value = (res.data as DailyCheckinStatusState) ?? { published: false, configuredDays: 0 };
    } catch (e) {
      status.value = { published: false, configuredDays: 0 };
    }
  };

  loadData();

  const slotTypeName = (ty: number) => {
    switch (ty) {
      case 1: return 'Equip';
      case 2: return 'Use';
      case 3: return 'Set-up';
      case 4: return 'Etc';
      case 5: return 'Cash';
      default: return '';
    }
  };

  const resetClick = async (record: DailyCheckinRewardState) => {
    setLoading(true);
    try {
      await resetReward(record);
      Message.success('已重置');
      await loadData();
    } finally {
      setLoading(false);
    }
  };

  // 图标加载失败的天，用 ? 占位
  const iconErrors = ref<Set<number>>(new Set());
  const onIconError = (day: number) => {
    iconErrors.value = new Set(iconErrors.value).add(day);
  };

  const dailyCheckinGrantForm = ref();
  const showGrantClick = (record: DailyCheckinRewardState) => {
    // 直接打开明细；若该天尚未配置，由明细页在“保存道具”时再创建当天记录，
    // 避免仅打开弹窗就生成空记录、导致“已配置天数 +1”与误显重置按钮。
    dailyCheckinGrantForm.value.initForm(record);
  };

  // ===== 上架 / 防误触 =====
  const publishVisible = ref(false);
  const publishing = ref(false);
  const publishForm = ref({ password: '', confirmed: false });

  const openPublish = () => {
    publishForm.value = { password: '', confirmed: false };
    publishVisible.value = true;
  };

  const handlePublishOk = async () => {
    if (!publishForm.value.confirmed) {
      Message.error('请先勾选确认项');
      return false;
    }
    if (!publishForm.value.password) {
      Message.error('请输入管理员密码');
      return false;
    }
    publishing.value = true;
    try {
      await publish();
      Message.success('已上架，签到面板将向玩家开放');
      publishVisible.value = false;
      await loadStatus();
    } catch (e: any) {
      Message.error(e?.response?.data?.message || '上架失败：请确认 28 天奖励均已配置');
      return false;
    } finally {
      publishing.value = false;
    }
    return true;
  };

  const doUnpublish = async () => {
    publishing.value = true;
    try {
      await unpublish();
      Message.success('已下架，玩家将无法看到签到面板');
      await loadStatus();
    } finally {
      publishing.value = false;
    }
  };
</script>

<style lang="less" scoped>
  .usage-alert {
    margin-bottom: 16px;
  }
  .usage-list {
    margin: 0;
    padding-left: 18px;
    line-height: 1.8;
  }
  .status-card {
    margin-bottom: 16px;
    background: var(--color-bg-2);
  }
  .status-text {
    color: var(--color-text-2);
  }
  .no-icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 32px;
    height: 32px;
    border: 1px dashed var(--color-border-2);
    border-radius: 4px;
    color: var(--color-text-3);
    font-weight: 600;
  }
  .daily-tabs {
    margin-top: 4px;
  }
</style>
