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

// ===== 动漫皮肤白名单（cashshop_window_anime）=====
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
