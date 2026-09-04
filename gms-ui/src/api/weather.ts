import axios from 'axios';

// 天气/昼夜管理系统 WebUI 后端接口（org.gms.controller.WeatherController）
// 切换天气的唯一入口，直接驱动服务端 WeatherService 发包给客户端，不经由 GM 指令。
// 注意：请求拦截器会自动把 payload 包成 { requestId, data: payload }，
// 因此这里只发送原始业务数据，不要再套 { data: ... }。

/** 获取当前天气/昼夜状态 */
export function getStatus() {
  return axios.post('/weather/v1/getStatus', {});
}

/** 获取已有天气列表（WeatherProfile 枚举） */
export function getProfiles() {
  return axios.post('/weather/v1/getProfiles', {});
}

/**
 * 设置时间
 * @param value day/noon/night/midnight/dawn/dusk/sunrise/sunset/数字分钟/auto(释放)
 */
export function setTime(value: string) {
  return axios.post('/weather/v1/setTime', { value });
}

/**
 * 设置天气
 * @param value clear/rain/snow/overcast/storm/blizzard/leaves/blossom/sandstorm/auto(释放)
 */
export function setSky(value: string) {
  return axios.post('/weather/v1/setSky', { value });
}

/** 设置裸天（只剩月亮星空） */
export function setBareSky(on: boolean) {
  return axios.post('/weather/v1/setBareSky', { on });
}

/** 获取当前天气模式（GLOBAL/INDEPENDENT）与 GeoIP 可用性 */
export function getMode() {
  return axios.post('/weather/v1/getMode', {});
}

/** 设置天气模式（互斥切换，与全局模式二选一） */
export function setMode(value: 'GLOBAL' | 'INDEPENDENT') {
  return axios.post('/weather/v1/setMode', { value });
}

/** 获取每个客户端的当前天气状态（独立模式监控） */
export function getClients() {
  return axios.post('/weather/v1/getClients', {});
}

/**
 * 预览某 IP 将获得的天气（GeoIP 自检）
 * @param ip 目标 IP
 */
export function weatherPreview(ip: string) {
  return axios.post('/weather/v1/weatherPreview', { value: ip });
}
