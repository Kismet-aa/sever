import axios from 'axios';
import { cashShopState } from '@/store/modules/cashShop/type';

export interface conditionState {
  id: number;
  subId: number;
  onSale?: number;
  pageNo: number;
  itemId?: number;
}

export interface cashShopFormState {
  sn: number;
  itemId: number;
  count?: number;
  price?: number;
  bonus?: number;
  priority?: number;
  period?: number;
  maplePoint?: number;
  meso?: number;
  forPremiumUser?: number;
  commodityGender?: number;
  onSale?: number;
  clz?: number;
  limit?: number;
  pbCash?: number;
  pbPoint?: number;
  pbGift?: number;
  packageSn?: number;
}

export interface batchFormState {
  data: cashShopState[];
  type: string;
  value?: number;
}

export function getAllCategoryList() {
  return axios.get('/cashShop/v1/getAllCategoryList');
}

export function getCommodityByCategory(condition: conditionState) {
  return axios.post('/cashShop/v1/getCommodityByCategory', condition);
}

export function onSale(data: cashShopFormState) {
  return axios.post('/cashShop/v1/onSale', data);
}

export function offSale(data: cashShopFormState) {
  return axios.post('/cashShop/v1/offSale', data);
}

export function batchOnSale(data: batchFormState) {
  return axios.post('/cashShop/v1/batchOnSale', data);
}

// ===== 窗口化商城商品货架（cashshop_window_item）=====
export interface windowItemState {
  id?: number;
  tab: number;
  cat: number;
  itemId: number;
  itemName?: string;
  price: number;
  count?: number;
  period?: number;
  gender?: number;
  priceType?: number;
  payItem?: number;
  payQty?: number;
  sortOrder?: number;
  enabled?: number;
  remark?: string;
}

export function getWindowItems() {
  return axios.get('/cashShop/v1/windowItems');
}

export function createWindowItem(data: windowItemState) {
  return axios.post('/cashShop/v1/windowItems', data);
}

export function updateWindowItem(id: number, data: windowItemState) {
  return axios.put(`/cashShop/v1/windowItems/${id}`, data);
}

export function deleteWindowItem(id: number) {
  return axios.delete(`/cashShop/v1/windowItems/${id}`);
}

export function reloadWindowItems() {
  return axios.post('/cashShop/v1/windowItems/reload');
}

// ===== 动漫皮肤（cashshop_window_anime）=====
export interface animeItemState {
  id?: number;
  itemId: number;
  itemName?: string;
  sortOrder?: number;
  onSale?: number;
  remark?: string;
}

export function getAnimeList() {
  return axios.get('/cashShop/v1/animeList');
}

export function createAnime(data: animeItemState) {
  return axios.post('/cashShop/v1/animeList', data);
}

export function updateAnime(id: number, data: animeItemState) {
  return axios.put(`/cashShop/v1/animeList/${id}`, data);
}

export function deleteAnime(id: number) {
  return axios.delete(`/cashShop/v1/animeList/${id}`);
}

// ===== 美发外观（cashshop_window_beauty：发型/脸型/肤色）=====
export interface beautyItemState {
  id?: number;
  itemId: number;
  type: number;          // 0=发型 1=脸型 2=肤色
  itemName?: string;
  priceType?: number;    // 0=点券(NX_CREDIT) 1=抵用券(MAPLE_POINT) 2=指定道具
  payItem?: number;
  payQty?: number;
  gender?: number;       // 0=男 1=女 2=通用
  sortOrder?: number;
  onSale?: number;
  remark?: string;
}

export function getBeautyList() {
  return axios.get('/cashShop/v1/beautyList');
}

export function createBeauty(data: beautyItemState) {
  return axios.post('/cashShop/v1/beautyList', data);
}

export function updateBeauty(id: number, data: beautyItemState) {
  return axios.put(`/cashShop/v1/beautyList/${id}`, data);
}

export function deleteBeauty(id: number) {
  return axios.delete(`/cashShop/v1/beautyList/${id}`);
}

// ===== 伤害皮肤（cashshop_window_damageskin：商城 tab=99 / cat=1）=====
export interface damageSkinItemState {
  id?: number;
  itemId: number;        // 伤害皮肤ID（DamageSkin.img，如 208/232/299）
  itemName?: string;     // 手动录入，伤害皮肤不在物品库无法自动匹配
  priceType?: number;    // 0=NX_PREPAID 1=点券 2=指定道具
  payItem?: number;      // price_type=2 时消耗的道具ID
  payQty?: number;       // price_type=2 时消耗的道具数量
  gender?: number;       // 0=男 1=女 2=通用
  sortOrder?: number;
  onSale?: number;       // 1=上架 0=下架
  remark?: string;
}

export function getDamageSkinList() {
  return axios.get('/cashShop/v1/damageSkinList');
}

export function createDamageSkin(data: damageSkinItemState) {
  return axios.post('/cashShop/v1/damageSkinList', data);
}

export function updateDamageSkin(id: number, data: damageSkinItemState) {
  return axios.put(`/cashShop/v1/damageSkinList/${id}`, data);
}

export function deleteDamageSkin(id: number) {
  return axios.delete(`/cashShop/v1/damageSkinList/${id}`);
}
