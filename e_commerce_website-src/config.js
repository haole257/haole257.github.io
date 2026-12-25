/* 前端配置：C 语言后端的 API 地址
 * 直接通过后端提供的地址打开网站（http://172.31.18.8:8080/ 或
 * http://127.0.0.1:8080/）时，接口自动使用当前同源地址，避免 HTTPS
 * 页面请求 HTTP 接口被浏览器的混合内容策略拦截。
 * 部署到 GitHub Pages 时仍回退到局域网后端地址。
 */
window.ECOM_CONFIG = (function () {
  var isLocalServer = window.location.protocol === 'http:' && window.location.port === '8080';
  return {
    apiBaseUrl: isLocalServer ? window.location.origin : 'http://172.31.18.8:8080',
    localAppUrl: 'http://172.31.18.8:8080/'
  };
})();