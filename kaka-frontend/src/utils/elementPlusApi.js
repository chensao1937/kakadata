// element-plus 桶文件的轻量替代：仅导出项目实际使用的 API，避免全量引入组件与样式。
import 'element-plus/es/components/message/style/css.mjs'
import 'element-plus/es/components/message-box/style/css.mjs'
import 'element-plus/es/components/config-provider/style/css.mjs'

export { ElMessage } from 'element-plus/es/components/message/index.mjs'
export { ElMessageBox } from 'element-plus/es/components/message-box/index.mjs'
export { ElConfigProvider } from 'element-plus/es/components/config-provider/index.mjs'
