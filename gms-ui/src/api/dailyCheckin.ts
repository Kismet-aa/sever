import axios from 'axios';

export interface DailyCheckinRewardState {
  id?: number;
  day?: number;
  iconItemId?: number;
  mesos?: number;
  slotType?: number;
  slotCount?: number;
  cycle?: number;
  comment?: string;
  /** 该天奖励明细数量（后端统计，不入库） */
  grantCount?: number;
}

export interface DailyCheckinGrantState {
  id?: number;
  rewardId?: number;
  itemId?: number;
  quantity?: number;
  expireDays?: number;
  /** 领取所需最低等级（0=不限） */
  requireLevel?: number;
  /** 领取所需最低 VIP 等级（0=不限） */
  requireVip?: number;
  orderNum?: number;
}

export interface ItemSearchState {
  id?: number;
  name?: string;
  /** 分类中文：装备/消耗/设置/其他/现金 */
  category?: string;
  /** 分类类型：1=装备 2=消耗 3=设置 4=其他 5=现金 */
  categoryType?: number;
  /** 部位（装备子类），非装备为 - */
  part?: string;
}

export interface DailyCheckinLogState {
  id?: number;
  charId?: number;
  charName?: string;
  ip?: string;
  day?: number;
  cycle?: number;
  claimTime?: string;
}

export interface DailyCheckinQueryState {
  charId?: number;
  charName?: string;
  startTime?: string;
  endTime?: string;
  cycle?: number;
  page?: number;
  size?: number;
}

export interface DailyCheckinCopyState {
  fromCycle?: number;
  toCycle?: number;
  password?: string;
}

export interface DailyCheckinStatusState {
  published?: boolean;
  configuredDays?: number;
}

/** 分页返回结构（后端 MyBatis-Flex 分页封装） */
export interface PageResult<T> {
  records: T[];
  pageNumber: number;
  pageSize: number;
  totalRow: number;
}

export function getRewards(condition: DailyCheckinRewardState) {
  return axios.post('/dailyCheckin/v1/getRewards', condition);
}

export function updateReward(data: DailyCheckinRewardState) {
  return axios.post('/dailyCheckin/v1/updateReward', data);
}

export function deleteReward(data: DailyCheckinRewardState) {
  return axios.post('/dailyCheckin/v1/deleteReward', data);
}

export function resetReward(data: DailyCheckinRewardState) {
  return axios.post('/dailyCheckin/v1/resetReward', data);
}

export function getGrants(condition: DailyCheckinRewardState) {
  return axios.post('/dailyCheckin/v1/getGrants', condition);
}

export function updateGrant(data: DailyCheckinGrantState) {
  return axios.post('/dailyCheckin/v1/updateGrant', data);
}

export function deleteGrant(data: DailyCheckinGrantState) {
  return axios.post('/dailyCheckin/v1/deleteGrant', data);
}

export function getLogs(condition: DailyCheckinQueryState) {
  return axios.post('/dailyCheckin/v1/getLogs', condition);
}

export function countLogs(condition: DailyCheckinQueryState) {
  return axios.post('/dailyCheckin/v1/countLogs', condition);
}

export function copyCycle(data: DailyCheckinCopyState) {
  return axios.post('/dailyCheckin/v1/copyCycle', data);
}

export function publish() {
  return axios.post('/dailyCheckin/v1/publish', {});
}

export function unpublish() {
  return axios.post('/dailyCheckin/v1/unpublish', {});
}

export function getStatus() {
  return axios.post('/dailyCheckin/v1/getStatus', {});
}

/** 物品搜索：走新版 /item/v1/search（拦截器自动包装 SubmitBody） */
export function searchItems(keyword: string, limit = 50) {
  return axios.post('/item/v1/search', { keyword, limit });
}

/** 单物品信息：走新版 /item/v1/info */
export function getItemInfo(id: number) {
  return axios.post('/item/v1/info', { id });
}
