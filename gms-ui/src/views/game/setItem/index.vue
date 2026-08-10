<template>
  <div class="container">
    <Breadcrumb />
    <a-alert type="info" class="usage-alert" :show-icon="true">
      <template #title>{{ $t('setItem.page.title') }}</template>
      <div>{{ $t('setItem.usage') }}</div>
    </a-alert>

    <a-card class="general-card" :title="$t('setItem.page.title')">
      <template #extra>
        <a-space>
          <a-button @click="fetchData">
            <template #icon><icon-refresh /></template>{{ $t('setItem.button.refresh') }}
          </a-button>
          <a-button @click="openImport">
            <template #icon><icon-upload /></template>{{ $t('setItem.button.import') }}
          </a-button>
          <a-button @click="doExportAll">
            <template #icon><icon-download /></template>{{ $t('setItem.button.exportAll') }}
          </a-button>
          <a-button type="primary" status="success" @click="doReload">
            <template #icon><icon-check-circle /></template>{{ $t('setItem.button.reload') }}
          </a-button>
          <a-button type="primary" @click="openCreate">
            <template #icon><icon-plus /></template>{{ $t('setItem.button.create') }}
          </a-button>
        </a-space>
      </template>

      <a-table row-key="id" :loading="loading" :data="tableData" :pagination="false" :bordered="{ cell: true }">
        <template #columns>
          <a-table-column :title="$t('setItem.column.setId')" data-index="setId" :width="100" align="center" />
          <a-table-column :title="$t('setItem.column.setName')" data-index="setName" :width="160" />
          <a-table-column :title="$t('setItem.column.completeCount')" data-index="completeCount" :width="100" align="center" />
          <a-table-column :title="$t('setItem.column.itemIds')" data-index="itemIds" :width="240">
            <template #cell="{ record }">
              <div class="wrap-text">{{ record.itemIds }}</div>
            </template>
          </a-table-column>
          <a-table-column :title="$t('setItem.column.tierCount')" :width="90" align="center">
            <template #cell="{ record }">{{ tierCountOf(record) }}</template>
          </a-table-column>
          <a-table-column :title="$t('setItem.column.enabled')" :width="80" align="center">
            <template #cell="{ record }">
              <a-tag :color="record.enabled ? 'green' : 'red'">{{ record.enabled ? 'Y' : 'N' }}</a-tag>
            </template>
          </a-table-column>
          <a-table-column :title="$t('setItem.column.action')" align="center" :width="320">
            <template #cell="{ record }">
              <a-space>
                <a-button size="small" @click="openEdit(record)">{{ $t('setItem.action.edit') }}</a-button>
                <a-button size="small" @click="doExport(record.setId)">{{ $t('setItem.action.export') }}</a-button>
                <a-button size="small" type="outline" @click="doWriteWz(record.setId)">{{ $t('setItem.action.writeWz') }}</a-button>
                <a-popconfirm :content="$t('setItem.message.deleteTip')" @ok="doDelete(record)">
                  <a-button size="small" status="danger">{{ $t('setItem.action.delete') }}</a-button>
                </a-popconfirm>
              </a-space>
            </template>
          </a-table-column>
        </template>
      </a-table>
    </a-card>

    <!-- 编辑对话框 -->
    <a-modal
      v-model:visible="editVisible"
      :title="editTitle"
      :width="960"
      :mask-closable="false"
      :on-before-ok="saveForm"
      @cancel="editVisible = false"
    >
      <!-- 顶部：粘贴 XML 预览填充 -->
      <a-divider orientation="left">{{ $t('setItem.form.xmlPaste') }}</a-divider>
      <a-space direction="vertical" style="width: 100%">
        <a-textarea
          v-model="pasteXml"
          :auto-size="{ minRows: 3, maxRows: 8 }"
          :placeholder="'<imgdir name=&quot;SetItemInfo.img&quot;>...<imgdir name=&quot;100&quot;>...</imgdir>'"
        />
        <a-button size="small" @click="doParseFill">
          <template #icon><icon-eye /></template>{{ $t('setItem.form.previewFill') }}
        </a-button>
        <a-alert v-if="parseFillMsg" type="warning" :show-icon="true">{{ parseFillMsg }}</a-alert>
      </a-space>

      <a-divider>{{ $t('setItem.form.basic') }}</a-divider>
      <a-form :model="form" layout="vertical">
        <a-row :gutter="16">
          <a-col :span="8">
            <a-form-item :label="$t('setItem.form.setId')">
              <a-input-number v-model="form.setId" :min="0" :precision="0" allow-clear placeholder="100" style="width: 100%" />
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item :label="$t('setItem.form.setName')"><a-input v-model="form.setName" allow-clear /></a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item :label="$t('setItem.form.completeCount')">
              <a-input-number v-model="form.completeCount" :min="0" :precision="0" allow-clear placeholder="最大件数" style="width: 100%" />
              <template #help>{{ $t('setItem.form.completeCountHelp') }}</template>
            </a-form-item>
          </a-col>
        </a-row>
        <a-row :gutter="16">
          <a-col :span="16">
            <a-form-item :label="$t('setItem.form.itemSelect')">
              <a-cascader
                v-model="itemCascader"
                :options="itemTree"
                multiple
                path-mode
                allow-search
                :max-tag-count="6"
                :placeholder="$t('setItem.form.itemSelectPlaceholder')"
                @change="onItemCascaderChange"
              />
              <template #help>
                <div class="wrap-text">{{ $t('setItem.form.selectedItemIds') }}{{ form.itemIds || $t('setItem.form.none') }}</div>
              </template>
            </a-form-item>
          </a-col>
          <a-col :span="4">
            <a-form-item :label="$t('setItem.form.enabled')">
              <a-switch :checked-value="1" :unchecked-value="0" v-model="form.enabled" />
            </a-form-item>
          </a-col>
          <a-col :span="4">
            <a-form-item :label="$t('setItem.form.sortOrder')">
              <a-input-number v-model="form.sortOrder" :min="0" :precision="0" allow-clear style="width: 100%" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-form-item :label="$t('setItem.form.remark')">
          <a-space direction="vertical" fill style="width: 100%">
            <a-textarea
              v-model="form.remark"
              allow-clear
              :auto-size="{ minRows: 2, maxRows: 10 }"
              :placeholder="$t('setItem.form.remarkPlaceholder')"
            />
            <a-button size="small" @click="generateRemark">
              <template #icon><icon-bulb /></template>{{ $t('setItem.form.generateRemark') }}
            </a-button>
          </a-space>
        </a-form-item>

        <a-divider>{{ $t('setItem.form.tiers') }}</a-divider>
        <a-alert v-if="maxCountExceeded" type="warning" style="margin-bottom: 8px">
          {{ $t('setItem.message.maxCountExceed') }}
        </a-alert>
        <a-space style="margin-bottom: 8px">
          <a-button size="small" @click="addTier">
            <template #icon><icon-plus /></template>{{ $t('setItem.tier.add') }}
          </a-button>
        </a-space>
        <div v-for="(tier, idx) in tiers" :key="idx" class="tier-card">
          <a-row :gutter="8" align="center">
            <a-col :span="4">
              <a-form-item :label="$t('setItem.tier.requiredCount')">
                <a-input-number v-model="tier.requiredCount" :min="1" :precision="0" allow-clear style="width: 100%" />
                <template #help v-if="Number(tier.requiredCount) > Number(form.completeCount || 0)">
                  <span style="color: rgb(var(--danger-6))">{{ $t('setItem.tier.exceedMax') }}</span>
                </template>
              </a-form-item>
            </a-col>
            <a-col :span="4">
              <a-form-item :label="$t('setItem.tier.finalDamage')">
                <a-input-number v-model="tier.finalDamagePercent" :min="0" :precision="0" allow-clear style="width: 100%" />
              </a-form-item>
            </a-col>
            <a-col :span="12">
              <a-form-item :label="$t('setItem.tier.skills')">
                <div style="display: flex; gap: 8px; align-items: flex-start; width: 100%">
                  <a-cascader
                    v-model="tier.skillCascaders"
                    :options="skillTree"
                    multiple
                    path-mode
                    :max-tag-count="3"
                    allow-search
                    :placeholder="$t('setItem.tier.skillPlaceholder')"
                    style="flex: 1; min-width: 0"
                  />
                  <a-input-number
                    v-model="tier.skillLevel"
                    :min="0"
                    :precision="0"
                    :placeholder="$t('setItem.tier.skillLevel')"
                    style="width: 120px"
                    allow-clear
                  />
                </div>
                <template #help>{{ $t('setItem.tier.skillHelp') }}</template>
              </a-form-item>
            </a-col>
            <a-col :span="4">
              <a-button status="danger" size="small" @click="removeTier(idx)">{{ $t('setItem.action.delete') }}</a-button>
            </a-col>
          </a-row>
          <a-row :gutter="8">
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.str')"><a-input-number v-model="tier.str" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.dex')"><a-input-number v-model="tier.dex" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.int_')"><a-input-number v-model="tier.int_" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.luk')"><a-input-number v-model="tier.luk" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.pad')"><a-input-number v-model="tier.pad" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.mad')"><a-input-number v-model="tier.mad" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.pdd')"><a-input-number v-model="tier.pdd" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.mdd')"><a-input-number v-model="tier.mdd" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
          </a-row>
          <a-row :gutter="8">
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.acc')"><a-input-number v-model="tier.acc" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.eva')"><a-input-number v-model="tier.eva" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.speed')"><a-input-number v-model="tier.speed" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.jump')"><a-input-number v-model="tier.jump" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.maxHp')"><a-input-number v-model="tier.maxHp" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
            <a-col :span="3"><a-form-item :label="$t('setItem.tier.maxMp')"><a-input-number v-model="tier.maxMp" :min="0" :precision="0" allow-clear style="width: 100%" /></a-form-item></a-col>
          </a-row>
        </div>
      </a-form>
    </a-modal>

    <!-- 导入对话框 -->
    <a-modal
      v-model:visible="importVisible"
      :title="$t('setItem.import.title')"
      :width="860"
      :mask-closable="false"
      :on-before-ok="doImport"
      @cancel="importVisible = false"
    >
      <a-alert>{{ $t('setItem.import.tip') }}</a-alert>
      <a-textarea
        v-model="importXml"
        :auto-size="{ minRows: 8, maxRows: 16 }"
        style="margin-top: 8px"
        placeholder="<imgdir name=&quot;SetItemInfo.img&quot;>...</imgdir>"
      />
      <a-space style="margin-top: 8px">
        <a-button @click="doPreview">{{ $t('setItem.import.preview') }}</a-button>
      </a-space>
      <div v-if="previewList.length">
        <a-alert v-if="hasConflict" type="warning">{{ $t('setItem.import.conflictTip') }}</a-alert>
        <a-checkbox v-if="hasConflict" v-model="overwrite">{{ $t('setItem.import.overwrite') }}</a-checkbox>
        <a-table :data="previewList" :pagination="false" size="small" style="margin-top: 8px">
          <template #columns>
            <a-table-column :title="$t('setItem.column.setId')" data-index="setId" :width="80" />
            <a-table-column :title="$t('setItem.column.setName')" data-index="setName" :width="140" />
            <a-table-column :title="$t('setItem.column.completeCount')" data-index="completeCount" :width="80" />
            <a-table-column :title="$t('setItem.column.tierCount')" data-index="tierCount" :width="80" />
            <a-table-column :title="$t('setItem.tier.finalDamage')" data-index="maxFinalDamagePercent" :width="100" />
            <a-table-column :title="$t('setItem.column.action')" :width="220">
              <template #cell="{ record }">
                <a-space>
                  <a-tag v-if="record.existsInDb" color="orange">{{ $t('setItem.import.existsDb') }}</a-tag>
                  <a-tag v-if="record.existsInWz" color="green">{{ $t('setItem.import.existsWz') }}</a-tag>
                  <a-tag v-else color="red">{{ $t('setItem.import.notInWz') }}</a-tag>
                </a-space>
              </template>
            </a-table-column>
          </template>
        </a-table>
      </div>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
  import { ref, reactive, computed } from 'vue';
  import { useI18n } from 'vue-i18n';
  import { Message } from '@arco-design/web-vue';
  import * as api from '@/api/setItem';
  import type { SetItemTier, SetItemSkill, WzTreeNode, SetItemParseFull } from '@/api/setItem';

  const { t } = useI18n();
  const loading = ref(false);
  const tableData = ref<any[]>([]);

  interface TierEdit {
    requiredCount: number;
    finalDamagePercent: number;
    // 多选技能：每项为一条级联 path（末位为 skillId）；skillLevel 为该档位所有技能的统一加成等级
    skillCascaders: any[][];
    skillLevel: number;
    str: number; dex: number; int_: number; luk: number;
    pad: number; mad: number; pdd: number; mdd: number;
    acc: number; eva: number; speed: number; jump: number;
    maxHp: number; maxMp: number;
  }

  const editVisible = ref(false);
  const editTitle = ref('');
  const form = reactive({
    id: undefined as number | undefined,
    setId: undefined as number | undefined,
    setName: '',
    completeCount: 0,
    itemIds: '',
    enabled: 1,
    sortOrder: 0,
    remark: '',
    tiersJson: '',
  });
  const tiers = ref<TierEdit[]>([]);
  const itemCascader = ref<any[][]>([]);

  // 级联树与 id->path 映射（用于回显）
  const itemTree = ref<WzTreeNode[]>([]);
  const skillTree = ref<WzTreeNode[]>([]);
  const itemIdPathMap = reactive<Record<string, string[]>>({});
  const skillIdPathMap = reactive<Record<string, string[]>>({});
  // 叶子 value -> label 映射（用于备注一键生成时显示技能名）
  const skillIdLabelMap = reactive<Record<string, string>>({});

  const pasteXml = ref('');
  const parseFillMsg = ref('');

  function buildPathMap(nodes: WzTreeNode[]): Record<string, string[]> {
    const map: Record<string, string[]> = {};
    const walk = (list: WzTreeNode[], prefix: string[]) => {
      for (const n of list) {
        const p = [...prefix, n.value];
        if (n.isLeaf) {
          map[n.value] = p;
        } else if (n.children) {
          walk(n.children, p);
        }
      }
    };
    walk(nodes, []);
    return map;
  }

  function buildLabelMap(nodes: WzTreeNode[]): Record<string, string> {
    const map: Record<string, string> = {};
    const walk = (list: WzTreeNode[]) => {
      for (const n of list) {
        if (n.isLeaf) {
          map[n.value] = n.label;
        } else if (n.children) {
          walk(n.children);
        }
      }
    };
    walk(nodes);
    return map;
  }

  async function loadTrees() {
    try {
      const [it, sk] = await Promise.all([api.itemTree(), api.skillTree()]);
      itemTree.value = it.data || [];
      skillTree.value = sk.data || [];
      Object.assign(itemIdPathMap, buildPathMap(itemTree.value));
      Object.assign(skillIdPathMap, buildPathMap(skillTree.value));
      Object.assign(skillIdLabelMap, buildLabelMap(skillTree.value));
    } catch (e) {
      Message.warning('加载 WZ 目录树失败（服务端 WZ 可能未就绪）');
    }
  }

  function emptyTier(): TierEdit {
    return {
      requiredCount: 1, finalDamagePercent: 0, skillCascaders: [], skillLevel: 1,
      str: 0, dex: 0, int_: 0, luk: 0, pad: 0, mad: 0, pdd: 0, mdd: 0,
      acc: 0, eva: 0, speed: 0, jump: 0, maxHp: 0, maxMp: 0,
    };
  }

  const maxCountExceeded = computed(() =>
    tiers.value.some((tt) => {
      const rc = Number(tt.requiredCount) || 0;
      const max = Number(form.completeCount) || 0;
      return rc > max;
    })
  );

  function tierCountOf(record: any) {
    try {
      return JSON.parse(record.tiersJson || '[]').length;
    } catch {
      return 0;
    }
  }

  function onItemCascaderChange(value: unknown) {
    const paths = (value as any[][] | undefined) || [];
    form.itemIds = paths.map((p) => p[p.length - 1]).join(',');
  }

  function buildSkills(tier: TierEdit): SetItemSkill[] {
    const result: SetItemSkill[] = [];
    const lvl = Number(tier.skillLevel) || 0;
    if (lvl <= 0) return result;
    const seen = new Set<number>();
    for (const path of tier.skillCascaders || []) {
      if (!path || !path.length) continue;
      const skillId = Number(path[path.length - 1]);
      if (skillId <= 0 || seen.has(skillId)) continue;
      seen.add(skillId);
      result.push({ skillId, level: lvl });
    }
    return result;
  }

  function mapTierToEdit(tt: SetItemTier): TierEdit {
    const skillCascaders: any[][] = (tt.skills || [])
      .map((s: any) => skillIdPathMap[String(s.skillId)])
      .filter(Boolean) as any[][];
    const skillLevel = tt.skills && tt.skills.length ? Number(tt.skills[0].level ?? 1) : 1;
    return {
      requiredCount: Number(tt.requiredCount ?? 1),
      finalDamagePercent: Number(tt.finalDamagePercent || 0),
      skillCascaders,
      skillLevel,
      str: Number(tt.str || 0), dex: Number(tt.dex || 0), int_: Number(tt.int_ || 0), luk: Number(tt.luk || 0),
      pad: Number(tt.pad || 0), mad: Number(tt.mad || 0), pdd: Number(tt.pdd || 0), mdd: Number(tt.mdd || 0),
      acc: Number(tt.acc || 0), eva: Number(tt.eva || 0), speed: Number(tt.speed || 0), jump: Number(tt.jump || 0),
      maxHp: Number(tt.maxHp || 0), maxMp: Number(tt.maxMp || 0),
    };
  }

  async function fetchData() {
    loading.value = true;
    try {
      const res = await api.list();
      tableData.value = res.data || [];
    } finally {
      loading.value = false;
    }
  }

  async function openCreate() {
    editTitle.value = t('setItem.button.create');
    await loadTrees();
    form.id = undefined;
    form.setId = undefined;
    form.setName = '';
    form.completeCount = 0;
    form.itemIds = '';
    form.enabled = 1;
    form.sortOrder = 0;
    form.remark = '';
    form.tiersJson = '';
    itemCascader.value = [];
    tiers.value = [emptyTier()];
    pasteXml.value = '';
    parseFillMsg.value = '';
    editVisible.value = true;
  }

  async function openEdit(record: any) {
    editTitle.value = t('setItem.action.edit');
    await loadTrees();
    const res = await api.getById(record.id);
    const d = res.data;
    form.id = d.id;
    form.setId = d.setId;
    form.setName = d.setName || '';
    form.completeCount = Number(d.completeCount ?? 0);
    form.itemIds = d.itemIds || '';
    form.enabled = d.enabled ?? 1;
    form.sortOrder = Number(d.sortOrder ?? 0);
    form.remark = d.remark || '';
    form.tiersJson = d.tiersJson || '';
    const parsed: SetItemTier[] = JSON.parse(d.tiersJson || '[]');
    tiers.value = parsed.length ? parsed.map(mapTierToEdit) : [emptyTier()];
    itemCascader.value = (d.itemIds || '')
      .split(',')
      .map((s: string) => s.trim())
      .filter(Boolean)
      .map((id: string) => itemIdPathMap[id])
      .filter(Boolean) as any[][];
    pasteXml.value = '';
    parseFillMsg.value = '';
    editVisible.value = true;
  }

  async function doParseFill() {
    if (!pasteXml.value.trim()) {
      Message.error('XML empty');
      return;
    }
    try {
      const res = await api.parseXml(pasteXml.value);
      const list: SetItemParseFull[] = res.data || [];
      if (list.length === 0) {
        Message.warning('未从 XML 解析出套装');
        return;
      }
      if (list.length > 1) {
        parseFillMsg.value = t('setItem.message.multiSet', { n: list.length });
      } else {
        parseFillMsg.value = '';
      }
      const s = list[0];
      form.setId = s.setId;
      form.setName = s.setName || '';
      form.completeCount = Number(s.completeCount ?? 0);
      form.itemIds = (s.itemIds || []).join(',');
      itemCascader.value = (s.itemIds || [])
        .map((id) => itemIdPathMap[String(id)])
        .filter(Boolean) as any[][];
      tiers.value = (s.tiers || []).length ? (s.tiers as SetItemTier[]).map(mapTierToEdit) : [emptyTier()];
      Message.success(t('setItem.message.parseFilled'));
    } catch (e: any) {
      Message.error(e?.response?.data?.message || '解析失败');
    }
  }

  function addTier() {
    tiers.value.push(emptyTier());
  }

  function removeTier(idx: number) {
    tiers.value.splice(idx, 1);
  }

  // 根据当前套装配置一键生成中文备注文案
  function generateRemark() {
    const attrDefs: [keyof TierEdit, string][] = [
      ['str', t('setItem.tier.str')], ['dex', t('setItem.tier.dex')],
      ['int_', t('setItem.tier.int_')], ['luk', t('setItem.tier.luk')],
      ['pad', t('setItem.tier.pad')], ['mad', t('setItem.tier.mad')],
      ['pdd', t('setItem.tier.pdd')], ['mdd', t('setItem.tier.mdd')],
      ['acc', t('setItem.tier.acc')], ['eva', t('setItem.tier.eva')],
      ['speed', t('setItem.tier.speed')], ['jump', t('setItem.tier.jump')],
      ['maxHp', t('setItem.tier.maxHp')], ['maxMp', t('setItem.tier.maxMp')],
    ];
    const name = form.setName || `套装${form.setId || ''}`;
    const maxc = Number(form.completeCount) || 0;
    const lines: string[] = [`【${name}】套装（最多${maxc}件）`];
    const sorted = [...tiers.value].sort(
      (a, b) => (Number(a.requiredCount) || 0) - (Number(b.requiredCount) || 0)
    );
    for (const tt of sorted) {
      const parts: string[] = [];
      for (const [k, label] of attrDefs) {
        const v = Number((tt as any)[k]) || 0;
        if (v) parts.push(`${label}+${v}`);
      }
      const fd = Number(tt.finalDamagePercent) || 0;
      if (fd) parts.push(`${t('setItem.tier.finalDamage')}+${fd}%`);
      const skls = (tt.skillCascaders || [])
        .map((p) => {
          const id = p && p.length ? String(p[p.length - 1]) : '';
          return (skillIdLabelMap[id] || id).replace(/\s*\(\d+\)\s*$/, '');
        })
        .filter(Boolean);
      if (skls.length) {
        const lv = Number(tt.skillLevel) || 0;
        parts.push(`${t('setItem.tier.skills')}：${skls.join('、')}${lv > 0 ? ` +${lv}级` : ''}`);
      }
      if (parts.length) lines.push(`${tt.requiredCount}件：${parts.join('，')}`);
    }
    form.remark = lines.join('\n');
    Message.success(t('setItem.message.remarkGenerated'));
  }

  async function saveForm() {
    if (form.setId === undefined || form.setId === null) {
      Message.error('setId required');
      return false;
    }
    if (maxCountExceeded.value) {
      Message.error(t('setItem.message.maxCountExceed'));
      return false;
    }
    const tierPayload: SetItemTier[] = tiers.value.map((tt) => ({
      requiredCount: Number(tt.requiredCount) || 0,
      finalDamagePercent: Number(tt.finalDamagePercent) || undefined,
      str: Number(tt.str) || undefined, dex: Number(tt.dex) || undefined, int_: Number(tt.int_) || undefined, luk: Number(tt.luk) || undefined,
      pad: Number(tt.pad) || undefined, mad: Number(tt.mad) || undefined, pdd: Number(tt.pdd) || undefined, mdd: Number(tt.mdd) || undefined,
      acc: Number(tt.acc) || undefined, eva: Number(tt.eva) || undefined, speed: Number(tt.speed) || undefined, jump: Number(tt.jump) || undefined,
      maxHp: Number(tt.maxHp) || undefined, maxMp: Number(tt.maxMp) || undefined,
      skills: buildSkills(tt),
    }));
    const payload = {
      id: form.id,
      setId: Number(form.setId),
      setName: form.setName,
      completeCount: Number(form.completeCount) || 0,
      itemIds: form.itemIds,
      enabled: form.enabled,
      sortOrder: Number(form.sortOrder) || 0,
      remark: form.remark,
      tiersJson: JSON.stringify(tierPayload),
    };
    await api.save(payload as any);
    Message.success(t('setItem.message.saved'));
    editVisible.value = false;
    fetchData();
    return true;
  }

  async function doDelete(record: any) {
    await api.removeSet(record.id);
    fetchData();
  }

  async function doReload() {
    const res = await api.reload();
    const warnings: string[] = res.data || [];
    if (warnings.length) {
      Message.warning(warnings.join('；'));
    } else {
      Message.success(t('setItem.message.reloadSuccess'));
    }
  }

  function downloadXml(filename: string, content: string) {
    const blob = new Blob([content], { type: 'application/xml' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  }

  async function doExport(setId: number) {
    const res = await api.exportXml(setId);
    downloadXml(`set_${setId}.xml`, res.data);
  }

  async function doExportAll() {
    const res = await api.exportAllXml();
    downloadXml('SetItemInfo.img.xml', res.data);
  }

  async function doWriteWz(setId: number) {
    const res = await api.writeWz(setId);
    const warnings: string[] = res.data || [];
    if (warnings.length) {
      Message.warning(warnings.join('；'));
    } else {
      Message.success(t('setItem.message.writeWzSuccess'));
    }
  }

  // 导入
  const importVisible = ref(false);
  const importXml = ref('');
  const previewList = ref<any[]>([]);
  const overwrite = ref(false);
  const hasConflict = computed(() => previewList.value.some((p) => p.existsInDb));

  function openImport() {
    importXml.value = '';
    previewList.value = [];
    overwrite.value = false;
    importVisible.value = true;
  }

  async function doPreview() {
    if (!importXml.value.trim()) {
      Message.error('XML empty');
      return;
    }
    const res = await api.importPreview(importXml.value);
    previewList.value = res.data || [];
  }

  async function doImport() {
    if (!importXml.value.trim()) {
      Message.error('XML empty');
      return false;
    }
    const res = await api.importConfirm({ xml: importXml.value, overwrite: overwrite.value });
    const warnings: string[] = res.data || [];
    if (warnings.length) {
      Message.warning(warnings.join('；'));
    } else {
      Message.success(t('setItem.message.saved'));
    }
    importVisible.value = false;
    fetchData();
    return true;
  }

  fetchData();
</script>

<style scoped>
  .usage-alert {
    margin-bottom: 12px;
  }
  .general-card {
    margin-bottom: 12px;
  }
  .tier-card {
    border: 1px dashed var(--color-border-2);
    border-radius: 4px;
    padding: 8px;
    margin-bottom: 8px;
  }
  .wrap-text {
    white-space: pre-wrap;
    word-break: break-all;
    line-height: 1.5;
  }
</style>
