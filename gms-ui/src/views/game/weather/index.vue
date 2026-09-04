<template>
  <div class="weather-page">
    <a-card class="weather-card" :bordered="false">
      <template #title>
        <span class="card-title-text">{{ t('weather.title') }}</span>
      </template>
      <template #extra>
        <a-button type="primary" size="small" :loading="loading" @click="refresh">
          <template #icon><span class="ico">↻</span></template>
          {{ t('weather.refresh') }}
        </a-button>
      </template>

      <a-spin :loading="loading">
        <!-- 互斥模式：全局 / 独立(按IP) —— 二者只能选其一 -->
        <div class="mode-bar">
          <button class="mode-opt" :class="{ active: mode === 'global' }" @click="switchMode('global')">
            <span class="mode-ico">🌐</span>
            <span class="mode-txt">
              <strong>{{ t('weather.scopeGlobal') }}</strong>
              <small>{{ t('weather.globalDesc') }}</small>
            </span>
          </button>
          <button class="mode-opt" :class="{ active: mode === 'independent' }" @click="switchMode('independent')">
            <span class="mode-ico">🖥️</span>
            <span class="mode-txt">
              <strong>{{ t('weather.scopeIndependent') }}</strong>
              <small>{{ t('weather.independentDesc') }}</small>
            </span>
          </button>
          <a-tooltip :content="t('weather.scopeHint')">
            <span class="scope-hint">?</span>
          </a-tooltip>
        </div>

        <!-- 全局模式：上层总开关 + 现有天气/昼夜功能 -->
        <div v-if="mode === 'global'" class="global-wrap">
          <!-- 上层入口：天气系统总开关 -->
          <div class="master-card" :class="{ off: !systemEnabled }">
            <div class="master-info">
              <span class="master-dot" :class="{ on: systemEnabled }" />
              <div>
                <div class="master-title">{{ t('weather.master') }}</div>
                <div class="master-sub">{{ systemEnabled ? t('weather.systemOn') : t('weather.systemOff') }}</div>
              </div>
            </div>
            <a-switch :checked="systemEnabled" @change="onMasterToggle" />
          </div>

          <div v-if="!systemEnabled" class="pending-banner">
            ⚠️ {{ t('weather.featurePending') }}
          </div>

          <div class="panel-grid">
            <!-- 当前状态 -->
            <section class="status-hero" :class="isNight ? 'is-night' : 'is-day'">
              <div class="hero-top">
                <div class="hero-icon">{{ isNight ? '🌙' : '☀️' }}</div>
                <div class="hero-meta">
                  <div class="hero-time">{{ timeText }}</div>
                  <div class="hero-sky">{{ skyNameText }}</div>
                </div>
                <div class="hero-badges">
                  <a-tag :color="status?.isNight ? 'blue' : 'gray'" size="small">
                    {{ status?.isNight ? 'Y' : 'N' }} · {{ t('weather.isNight') }}
                  </a-tag>
                  <a-tag :color="status?.isTimeOverridden ? 'orange' : 'green'" size="small">
                    {{ status?.isTimeOverridden ? 'Y' : 'N' }} · {{ t('weather.isTimeOverridden') }}
                  </a-tag>
                  <a-tag :color="status?.isBareSky ? 'purple' : 'gray'" size="small">
                    {{ status?.isBareSky ? 'Y' : 'N' }} · {{ t('weather.isBareSky') }}
                  </a-tag>
                </div>
              </div>

              <!-- 24h 时间轴 -->
              <div class="time-strip">
                <div class="time-strip-track" />
                <div class="time-strip-marker" :style="{ left: timePercent + '%' }">
                  <span class="time-strip-dot" />
                </div>
              </div>
              <div class="time-strip-axis">
                <span>00:00</span><span>06:00</span><span>12:00</span><span>18:00</span><span>24:00</span>
              </div>

              <div class="hero-foot">
                <span class="foot-label">{{ t('weather.nightLevel') }}</span>
                <span class="foot-value">{{ status?.nightLevel ?? '-' }}</span>
              </div>
            </section>

            <!-- 控制区 -->
            <section class="controls">
              <div class="ctrl-card">
                <div class="ctrl-head">
                  <span class="ctrl-dot dot-time" />
                  {{ t('weather.setTime') }}
                </div>
                <div class="chip-grid">
                  <button
                    v-for="p in timePresets"
                    :key="p"
                    class="chip"
                    :class="{ active: activeTime === p }"
                    @click="doSetTime(p)"
                  >
                    <span class="chip-icon">{{ timeIcon[p] }}</span>
                    <span class="chip-label">{{ p }}</span>
                  </button>
                  <button class="chip chip-auto" @click="doSetTime('auto')">
                    <span class="chip-icon">🔄</span>
                    <span class="chip-label">{{ t('weather.auto') }}</span>
                  </button>
                </div>
              </div>

              <div class="ctrl-card">
                <div class="ctrl-head">
                  <span class="ctrl-dot dot-sky" />
                  {{ t('weather.setSky') }}
                </div>
                <div class="chip-grid">
                  <button
                    v-for="p in profiles"
                    :key="p"
                    class="chip"
                    :class="{ active: activeSky === p }"
                    @click="doSetSky(p)"
                  >
                    <span class="chip-icon">{{ profileIcon[p] || '🌤️' }}</span>
                    <span class="chip-label">{{ p }}</span>
                  </button>
                  <button class="chip chip-auto" @click="doSetSky('auto')">
                    <span class="chip-icon">🔄</span>
                    <span class="chip-label">{{ t('weather.auto') }}</span>
                  </button>
                </div>
              </div>

              <div class="ctrl-card bare-card">
                <div class="bare-info">
                  <span class="ctrl-dot dot-bare" />
                  <div>
                    <div class="bare-title">{{ t('weather.bareSky') }}</div>
                    <div class="bare-desc">{{ t('weather.bareSkyDesc') }}</div>
                  </div>
                </div>
                <a-switch :checked="isBare" @change="handleBareSky" />
              </div>
            </section>
          </div>
        </div>

        <!-- 独立模式：按客户端 IP 各自独立控制，并监控每台客户端 -->
        <div v-else class="independent">
          <a-alert v-if="!geoipAvailable" type="warning" class="geoip-alert">
            {{ t('weather.geoipMissing') }}
          </a-alert>

          <!-- 目标 IP 预览 -->
          <section class="ind-preview">
            <div class="ctrl-head">
              <span class="ctrl-dot dot-ip" />
              {{ t('weather.ipPreview') }}
            </div>
            <div class="ip-row">
              <a-input v-model="previewIp" :placeholder="t('weather.ipPlaceholder')" allow-clear style="max-width: 300px" />
              <a-button type="primary" :loading="previewLoading" @click="doPreview">{{ t('weather.preview') }}</a-button>
            </div>
            <a-descriptions v-if="preview" :column="2" size="small" bordered class="ip-result">
              <a-descriptions-item :label="t('weather.ip')">{{ preview.ip }}</a-descriptions-item>
              <a-descriptions-item :label="t('weather.timezone')">{{ preview.timezone }}</a-descriptions-item>
              <a-descriptions-item :label="t('weather.localTime')">{{ preview.localTime }}</a-descriptions-item>
              <a-descriptions-item :label="t('weather.sky')">{{ preview.skyName }}</a-descriptions-item>
              <a-descriptions-item :label="t('weather.windStrength')">{{ preview.windStrength }}</a-descriptions-item>
              <a-descriptions-item :label="t('weather.windDirection')">{{ preview.windDirDeg }}° ({{ azimuth(preview.windDirection) }})</a-descriptions-item>
            </a-descriptions>
          </section>

          <!-- 每客户端监控表格 -->
          <section class="ind-table">
            <div class="table-head">
              <div class="ctrl-head">
                <span class="ctrl-dot dot-ip" />
                {{ t('weather.clientMonitor') }}
              </div>
              <a-button size="small" :loading="clientsLoading" @click="loadClients">
                <template #icon><span class="ico">↻</span></template>
                {{ t('weather.refresh') }}
              </a-button>
            </div>
            <a-table
              :data="clients"
              :loading="clientsLoading"
              :pagination="false"
              size="small"
              row-key="charId"
              :scroll="{ y: 360 }"
              class="client-table"
            >
              <template #columns>
                <a-table-column :title="t('weather.ip')">
                  <template #cell="{ record }">{{ record.ip }}</template>
                </a-table-column>
                <a-table-column :title="t('weather.timezone')">
                  <template #cell="{ record }">{{ record.timezone }}</template>
                </a-table-column>
                <a-table-column :title="t('weather.localTime')">
                  <template #cell="{ record }">{{ record.localTime }}</template>
                </a-table-column>
                <a-table-column :title="t('weather.sky')">
                  <template #cell="{ record }">{{ record.skyName }}</template>
                </a-table-column>
                <a-table-column :title="t('weather.windStrength')">
                  <template #cell="{ record }">
                    <div class="wind-cell">
                      <a-progress :percent="Math.round((record.windStrength / 255) * 100)" :show-text="false" size="small" class="wind-bar" />
                      <span class="wind-num">{{ record.windStrength }}</span>
                    </div>
                  </template>
                </a-table-column>
                <a-table-column :title="t('weather.windDirection')">
                  <template #cell="{ record }">
                    <span class="wind-dir">{{ record.windDirDeg }}°</span>
                    <span class="wind-azimuth">{{ azimuth(record.windDirection) }}</span>
                  </template>
                </a-table-column>
                <a-table-column :title="t('weather.lastUpdate')">
                  <template #cell="{ record }">{{ fmtTime(record.lastUpdate) }}</template>
                </a-table-column>
              </template>
            </a-table>
            <a-empty v-if="!clients.length && !clientsLoading" :description="t('weather.noClients')" />
          </section>
        </div>
      </a-spin>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue';
import { useI18n } from 'vue-i18n';
import { Message } from '@arco-design/web-vue';
import { getStatus, getProfiles, setTime, setSky, setBareSky, getMode, setMode, getClients, weatherPreview } from '@/api/weather';

const { t } = useI18n();
const loading = ref(false);
const status = ref<any>(null);
const profiles = ref<string[]>([]);
const mode = ref<'global' | 'independent'>('global');
const systemEnabled = ref(true);
const clients = ref<any[]>([]);
const clientsLoading = ref(false);
const previewIp = ref('');
const preview = ref<any>(null);
const previewLoading = ref(false);
const geoipAvailable = ref(true);

const timePresets = ['day', 'noon', 'night', 'midnight', 'dawn', 'dusk', 'sunrise', 'sunset'];

const timeIcon: Record<string, string> = {
  day: '☀️',
  noon: '🌞',
  night: '🌙',
  midnight: '🌌',
  dawn: '🌅',
  dusk: '🌇',
  sunrise: '🌄',
  sunset: '🌆',
};
const profileIcon: Record<string, string> = {
  clear: '☀️',
  rain: '🌧️',
  snow: '❄️',
  overcast: '☁️',
  storm: '⛈️',
  blizzard: '🌨️',
  leaves: '🍃',
  blossom: '🌸',
  sandstorm: '🌪️',
};

const isNight = computed(() => !!status.value?.isNight);
const isBare = computed(() => !!status.value?.isBareSky);
const timeText = computed(() => (status.value ? formatTime(status.value.minuteOfDay) : '--:--'));
const skyNameText = computed(() => status.value?.skyName || '-');
const timePercent = computed(() => (status.value ? (status.value.minuteOfDay / 1440) * 100 : 0));

const activeSky = computed(() => (status.value ? status.value.skyName : ''));
const activeTime = computed(() =>
  status.value && status.value.isTimeOverridden ? presetForMinute(status.value.minuteOfDay) : '',
);

function presetForMinute(minuteOfDay: number) {
  const h = Math.floor(minuteOfDay / 60) % 24;
  if (h >= 5 && h < 8) return 'dawn';
  if (h >= 8 && h < 11) return 'day';
  if (h >= 11 && h < 14) return 'noon';
  if (h >= 14 && h < 17) return 'sunset';
  if (h >= 17 && h < 19) return 'dusk';
  if (h >= 19 || h < 5) return 'night';
  return '';
}

function formatTime(minuteOfDay: number) {
  const h = Math.floor(minuteOfDay / 60) % 24;
  const m = minuteOfDay % 60;
  return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`;
}

// 全局总开关：后端接入中，当前为布局预览
function onMasterToggle(v: any) {
  systemEnabled.value = Boolean(v);
  Message.info(t('weather.featurePending'));
}

async function refresh() {
  loading.value = true;
  try {
    const [s, p] = await Promise.all([getStatus(), getProfiles()]);
    status.value = s.data ?? null;
    profiles.value = p.data ?? [];
  } finally {
    loading.value = false;
  }
}

async function doSetTime(v: string) {
  const r: any = await setTime(v);
  if (r.code === 20000) {
    Message.success(t('weather.success'));
    await refresh();
  } else {
    Message.error(t('weather.failed'));
  }
}

async function doSetSky(v: string) {
  const r: any = await setSky(v);
  if (r.code === 20000) {
    Message.success(t('weather.success'));
    await refresh();
  } else {
    Message.error(t('weather.failed'));
  }
}

function handleBareSky(v: any) {
  doSetBareSky(Boolean(v));
}

async function doSetBareSky(v: boolean) {
  const r: any = await setBareSky(v);
  if (r.code === 20000) {
    Message.success(t('weather.success'));
    await refresh();
  } else {
    Message.error(t('weather.failed'));
  }
}

async function fetchMode() {
  try {
    const r: any = await getMode();
    if (r?.code === 20000 && r.data) {
      mode.value = r.data.mode === 'INDEPENDENT' ? 'independent' : 'global';
      geoipAvailable.value = !!r.data.geoipAvailable;
    }
  } catch (e) {
    // keep the default layout
  }
}

async function switchMode(target: 'global' | 'independent') {
  const r: any = await setMode(target === 'independent' ? 'INDEPENDENT' : 'GLOBAL');
  if (r?.code === 20000) {
    mode.value = target;
    geoipAvailable.value = !!(r.data && r.data.geoipAvailable);
    Message.success(t('weather.modeSwitched'));
    if (target === 'independent') {
      loadClients();
    } else {
      await refresh();
    }
  } else {
    Message.error(t('weather.failed'));
  }
}

async function loadClients() {
  clientsLoading.value = true;
  try {
    const r: any = await getClients();
    clients.value = r?.data ?? [];
  } finally {
    clientsLoading.value = false;
  }
}

async function doPreview() {
  if (!previewIp.value.trim()) {
    Message.warning(t('weather.ipPlaceholder'));
    return;
  }
  previewLoading.value = true;
  try {
    const r: any = await weatherPreview(previewIp.value.trim());
    preview.value = r?.data ?? null;
  } finally {
    previewLoading.value = false;
  }
}

function azimuth(dirByte: number) {
  const dirs = ['N', 'NE', 'E', 'SE', 'S', 'SW', 'W', 'NW'];
  return dirs[Math.round(((dirByte / 256) * 360) / 45) % 8];
}

function fmtTime(ts: number) {
  if (!ts) return '-';
  return new Date(ts).toLocaleTimeString();
}

let pollTimer: any = null;
function startPolling() {
  stopPolling();
  pollTimer = setInterval(() => {
    if (mode.value === 'independent') loadClients();
  }, 15000);
}
function stopPolling() {
  if (pollTimer) {
    clearInterval(pollTimer);
    pollTimer = null;
  }
}

onMounted(async () => {
  await fetchMode();
  await refresh();
  startPolling();
});

onUnmounted(stopPolling);
</script>

<style scoped>
.weather-page {
  padding: 16px;
}
.weather-card {
  border-radius: 12px;
}
.card-title-text {
  font-weight: 600;
  font-size: 15px;
}
.ico {
  font-size: 14px;
}

/* 互斥模式选择 */
.mode-bar {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}
.mode-opt {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 12px;
  text-align: left;
  padding: 14px 16px;
  border: 1.5px solid var(--color-border-2);
  border-radius: 12px;
  background: var(--color-bg-2);
  cursor: pointer;
  transition: all 0.2s;
}
.mode-opt:hover {
  border-color: var(--color-border-3);
}
.mode-opt.active {
  border-color: rgb(var(--primary-6));
  background: var(--color-primary-light-1);
  box-shadow: 0 0 0 3px var(--color-primary-light-3);
}
.mode-ico {
  font-size: 26px;
  line-height: 1;
}
.mode-txt {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.mode-txt strong {
  font-size: 14px;
  color: var(--color-text-1);
}
.mode-txt small {
  font-size: 12px;
  color: var(--color-text-3);
}
.scope-hint {
  align-self: center;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background: var(--color-fill-3);
  color: var(--color-text-3);
  font-size: 12px;
  cursor: help;
  flex: none;
}

/* 全局模式 */
.global-wrap {
  margin-top: 16px;
}
.master-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 18px;
  border: 1px solid var(--color-border-2);
  border-radius: 12px;
  background: linear-gradient(135deg, var(--color-fill-1), var(--color-bg-2));
}
.master-card.off {
  opacity: 0.7;
}
.master-info {
  display: flex;
  align-items: center;
  gap: 12px;
}
.master-dot {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  background: var(--color-text-4);
  transition: all 0.2s;
}
.master-dot.on {
  background: #00b42a;
  box-shadow: 0 0 8px rgba(0, 180, 42, 0.6);
}
.master-title {
  font-weight: 600;
  color: var(--color-text-1);
}
.master-sub {
  font-size: 12px;
  color: var(--color-text-3);
}
.pending-banner {
  margin-top: 12px;
  padding: 10px 14px;
  border-radius: 8px;
  background: var(--color-warning-light-1);
  color: var(--color-warning-dark-2);
  font-size: 13px;
}

.panel-grid {
  margin-top: 16px;
  display: grid;
  grid-template-columns: minmax(260px, 1fr) minmax(320px, 1.5fr);
  gap: 16px;
  align-items: start;
}
@media (max-width: 900px) {
  .panel-grid {
    grid-template-columns: 1fr;
  }
}

/* 当前状态 */
.status-hero {
  border-radius: 12px;
  padding: 16px;
  color: #fff;
  overflow: hidden;
}
.status-hero.is-night {
  background: linear-gradient(135deg, #161d3a 0%, #2c3a66 100%);
  color: #cdd8ff;
}
.status-hero.is-day {
  background: linear-gradient(135deg, #4a7bd6 0%, #7fb2ff 100%);
  color: #ffffff;
}
.hero-top {
  display: flex;
  align-items: center;
  gap: 14px;
}
.hero-icon {
  font-size: 38px;
  line-height: 1;
}
.hero-meta {
  flex: 1;
}
.hero-time {
  font-size: 28px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
.hero-sky {
  font-size: 13px;
  opacity: 0.85;
}
.hero-badges {
  display: flex;
  flex-direction: column;
  gap: 6px;
  align-items: flex-end;
}
.time-strip {
  position: relative;
  height: 10px;
  margin: 16px 0 6px;
  border-radius: 6px;
}
.time-strip-track {
  position: absolute;
  inset: 0;
  border-radius: 6px;
  background: linear-gradient(
    90deg,
    #0b1026 0%,
    #2c3a66 12%,
    #6a4b7a 22%,
    #ffd97a 33%,
    #aee1ff 50%,
    #ffd97a 67%,
    #e0825a 78%,
    #2c3a66 90%,
    #0b1026 100%
  );
}
.time-strip-marker {
  position: absolute;
  top: 50%;
  width: 14px;
  height: 14px;
  transform: translate(-50%, -50%);
  transition: left 0.4s ease;
}
.time-strip-dot {
  display: block;
  width: 14px;
  height: 14px;
  border-radius: 50%;
  background: #fff;
  border: 2px solid #333;
  box-shadow: 0 0 6px rgba(0, 0, 0, 0.4);
}
.time-strip-axis {
  display: flex;
  justify-content: space-between;
  font-size: 11px;
  opacity: 0.8;
}
.hero-foot {
  display: flex;
  justify-content: space-between;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid rgba(255, 255, 255, 0.2);
  font-size: 13px;
}
.foot-label {
  opacity: 0.85;
}

/* 控制区 */
.controls {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.ctrl-card {
  border: 1px solid var(--color-border-2);
  border-radius: 12px;
  padding: 14px 16px;
  background: var(--color-bg-2);
}
.ctrl-head {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
  color: var(--color-text-1);
  margin-bottom: 12px;
}
.ctrl-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}
.dot-time {
  background: #ffb400;
}
.dot-sky {
  background: #165dff;
}
.dot-bare {
  background: #9f7cff;
}
.chip-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border: 1px solid var(--color-border-2);
  border-radius: 999px;
  background: var(--color-bg-1);
  color: var(--color-text-1);
  cursor: pointer;
  font-size: 13px;
  transition: all 0.15s;
}
.chip:hover {
  border-color: rgb(var(--primary-6));
}
.chip.active {
  background: rgb(var(--primary-6));
  border-color: rgb(var(--primary-6));
  color: #fff;
}
.chip-auto {
  border-style: dashed;
  color: var(--color-text-3);
}
.chip-icon {
  font-size: 15px;
}
.bare-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.bare-info {
  display: flex;
  align-items: flex-start;
  gap: 8px;
}
.bare-title {
  font-weight: 600;
  color: var(--color-text-1);
}
.bare-desc {
  font-size: 12px;
  color: var(--color-text-3);
  margin-top: 2px;
}

/* 独立模式占位 */
.independent {
  margin-top: 16px;
}
.ind-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 40px 20px;
  border: 1px dashed var(--color-border-3);
  border-radius: 12px;
  background: var(--color-fill-1);
  text-align: center;
}
.ind-ico {
  font-size: 44px;
}
.ind-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--color-text-1);
}
.ind-desc {
  font-size: 13px;
  color: var(--color-text-3);
  max-width: 360px;
}
.ind-fields {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  justify-content: center;
  margin-top: 6px;
}

/* 独立模式：监控 */
.geoip-alert {
  margin-bottom: 12px;
}
.ind-preview {
  margin-top: 16px;
  padding: 14px 16px;
  border: 1px solid var(--color-border-2);
  border-radius: 12px;
  background: var(--color-bg-2);
}
.ip-row {
  display: flex;
  gap: 12px;
  margin-top: 10px;
  flex-wrap: wrap;
}
.ip-result {
  margin-top: 12px;
}
.ind-table {
  margin-top: 16px;
  padding: 14px 16px;
  border: 1px solid var(--color-border-2);
  border-radius: 12px;
  background: var(--color-bg-2);
}
.table-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.client-table {
  margin-top: 4px;
}
.wind-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}
.wind-bar {
  width: 90px;
}
.wind-num {
  font-size: 12px;
  color: var(--color-text-2);
  font-variant-numeric: tabular-nums;
}
.wind-dir {
  font-weight: 600;
  color: var(--color-text-1);
  font-variant-numeric: tabular-nums;
}
.wind-azimuth {
  margin-left: 6px;
  font-size: 12px;
  color: var(--color-text-3);
}
.dot-ip {
  background: #ff7d00;
}
</style>
