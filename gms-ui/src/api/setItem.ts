import axios from 'axios';

export interface SetItemSkill {
  skillId: number;
  level: number;
}

export interface SetItemTier {
  requiredCount: number;
  str?: number;
  dex?: number;
  int_?: number;
  luk?: number;
  pad?: number;
  mad?: number;
  pdd?: number;
  mdd?: number;
  acc?: number;
  eva?: number;
  speed?: number;
  jump?: number;
  maxHp?: number;
  maxMp?: number;
  finalDamagePercent?: number;
  damageSkinId?: number;
  skills?: SetItemSkill[];
}

export interface SetItemForm {
  id?: number;
  setId: number | null;
  setName: string;
  completeCount: number;
  itemIds: string;
  enabled: number;
  sortOrder: number;
  remark: string;
  tiersJson: string;
}

export interface SetItemImportPreview {
  setId: number;
  setName: string;
  completeCount: number;
  itemIds: string;
  tierCount: number;
  maxFinalDamagePercent: number;
  damageSkinId: number;
  existsInDb: boolean;
  existsInWz: boolean;
}

export interface WzTreeNode {
  label: string;
  value: string;
  isLeaf: boolean;
  children?: WzTreeNode[];
}

export interface SetItemParseFull {
  setId: number;
  setName: string;
  completeCount: number;
  itemIds: number[];
  tiers: SetItemTier[];
  existsInDb: boolean;
  existsInWz: boolean;
}

export function list() {
  return axios.get('/setItem/v1/list');
}

export function getById(id: number) {
  return axios.get(`/setItem/v1/get/${id}`);
}

export function save(data: SetItemForm) {
  return axios.post('/setItem/v1/save', data);
}

export function removeSet(id: number) {
  return axios.post('/setItem/v1/delete', id);
}

export function reload() {
  return axios.post('/setItem/v1/reload');
}

export function importPreview(xml: string) {
  return axios.post('/setItem/v1/importPreview', xml);
}

export function importConfirm(payload: { xml: string; overwrite: boolean }) {
  return axios.post('/setItem/v1/importConfirm', payload);
}

export function exportXml(setId: number) {
  return axios.get('/setItem/v1/exportXml', { params: { setId } });
}

export function exportAllXml() {
  return axios.get('/setItem/v1/exportAllXml');
}

export function writeWz(setId: number) {
  return axios.post('/setItem/v1/writeWz', setId);
}

export function parseXml(xml: string) {
  return axios.post('/setItem/v1/parseXml', xml);
}

export function itemTree() {
  return axios.get('/setItem/v1/itemTree');
}

export function skillTree() {
  return axios.get('/setItem/v1/skillTree');
}
