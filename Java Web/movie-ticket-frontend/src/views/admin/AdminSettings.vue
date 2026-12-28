<template>
  <div>
    <AdminPageHeader
      title="权限与配置"
      description="维护角色权限分配与系统动态配置（锁座时长、订单超时、积分比例等）"
    />

    <el-tabs v-model="activeTab" class="settings-tabs">
      <!-- ---------------- 角色权限 ---------------- -->
      <el-tab-pane label="角色权限" name="roles">
        <div class="settings-layout">
          <div class="ui-surface role-panel">
            <h3 class="panel-title">角色列表</h3>
            <div v-for="r in roles" :key="r.id" class="role-item" :class="{ 'is-active': selectedRoleId === r.id }"
              @click="selectRole(r)">
              <div class="ri-top">
                <b>{{ r.name }}</b>
                <el-tag size="small" :type="r.status === 1 ? 'success' : 'info'" effect="plain">
                  {{ r.status === 1 ? '启用' : '禁用' }}
                </el-tag>
              </div>
              <div class="ri-sub">{{ r.code }} · {{ r.permissionCount || 0 }} 项权限 / {{ r.userCount || 0 }} 位用户</div>
              <div v-if="r.code !== 'ADMIN'" class="ri-actions">
                <el-button link size="small" type="warning" @click.stop="toggleRole(r)">
                  {{ r.status === 1 ? '禁用' : '启用' }}
                </el-button>
              </div>
            </div>
          </div>

          <div class="ui-surface perm-panel" v-loading="permLoading">
            <div class="perm-head">
              <h3 class="panel-title">{{ selectedRole?.name || '角色' }} · 权限分配</h3>
              <el-button type="primary" :loading="saving" @click="savePermissions">保存权限</el-button>
            </div>
            <p class="field-tip">勾选该角色可访问的权限；ADMIN 角色必须保留「数据统计」权限以避免后台锁死。</p>
            <el-checkbox-group v-model="checkedPermissions" class="perm-group">
              <div v-for="p in permissions" :key="p.id" class="perm-row">
                <el-checkbox :value="p.id">
                  <b>{{ p.name }}</b>
                  <span class="perm-code">{{ p.code }}</span>
                  <el-tag size="small" effect="plain" type="info">{{ typeLabel(p.type) }}</el-tag>
                  <span v-if="p.path" class="perm-path">{{ p.path }}</span>
                </el-checkbox>
              </div>
            </el-checkbox-group>
          </div>
        </div>
      </el-tab-pane>

      <!-- ---------------- 系统配置 ---------------- -->
      <el-tab-pane label="系统配置" name="configs">
        <AdminTable
          :data="configs"
          :columns="configColumns"
          :loading="configLoading"
          :total="configs.length"
          :show-pagination="false"
          :show-export="false"
          storage-key="admin_settings"
          export-name="系统配置"
          :operation-width="180"
          @refresh="loadConfigs"
        >
          <template #toolbar>
            <el-button type="primary" @click="openConfigDialog()">
              <el-icon><Plus /></el-icon>新增配置
            </el-button>
          </template>
          <template #operation="{ row }">
            <el-button link type="primary" @click="openConfigDialog(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDeleteConfig(row)">删除</el-button>
          </template>
        </AdminTable>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="configVisible" :title="configForm.id ? '编辑系统配置' : '新增系统配置'" width="480px" :close-on-click-modal="false">
      <el-form :model="configForm" label-width="90px">
        <el-form-item label="配置键" required>
          <el-input v-model="configForm.configKey" :disabled="!!configForm.id" placeholder="如 order.lock.minutes" />
        </el-form-item>
        <el-form-item label="配置值" required>
          <el-input v-model="configForm.configValue" placeholder="请输入配置值" />
        </el-form-item>
        <el-form-item label="配置说明">
          <el-input v-model="configForm.configDesc" type="textarea" :rows="2" maxlength="255" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="configVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveConfig">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminPageHeader from '@/components/admin/AdminPageHeader.vue'
import AdminTable from '@/components/admin/AdminTable.vue'
import {
  getAdminRoles, getAdminPermissions, setAdminRolePermissions, patchAdminRoleStatus,
  getAdminConfigs, createAdminConfig, updateAdminConfig, deleteAdminConfig
} from '@/api/admin'

const activeTab = ref('roles')
const loading = ref(false)
const permLoading = ref(false)
const saving = ref(false)
const configLoading = ref(false)
const roles = ref([])
const permissions = ref([])
const checkedPermissions = ref([])
const selectedRoleId = ref(null)
const configs = ref([])
const configVisible = ref(false)
const configForm = reactive({ id: null, configKey: '', configValue: '', configDesc: '' })

const configColumns = [
  { prop: 'id', label: 'ID', width: 80 },
  { prop: 'configKey', label: '配置键', minWidth: 220, required: true },
  { prop: 'configValue', label: '配置值', minWidth: 180 },
  { prop: 'configDesc', label: '配置说明', minWidth: 240 },
  { prop: 'updateTime', label: '更新时间', width: 165, formatter: v => (v ? String(v).replace('T', ' ').slice(0, 19) : '-') }
]

const selectedRole = computed(() => roles.value.find(r => r.id === selectedRoleId.value) || null)
function typeLabel(v) { return { 1: '菜单', 2: '按钮', 3: '接口' }[v] || '-' }

async function loadRoles() {
  roles.value = await getAdminRoles()
  if (!selectedRoleId.value && roles.value.length) {
    selectedRoleId.value = roles.value.find(r => r.code === 'ADMIN')?.id || roles.value[0].id
  }
  await loadPermissions()
}
async function loadPermissions() {
  if (!selectedRoleId.value) return
  permLoading.value = true
  try {
    permissions.value = await getAdminPermissions(selectedRoleId.value)
    checkedPermissions.value = permissions.value.filter(p => p.granted).map(p => p.id)
  } finally { permLoading.value = false }
}
function selectRole(r) {
  selectedRoleId.value = r.id
  loadPermissions()
}
async function savePermissions() {
  saving.value = true
  try {
    await setAdminRolePermissions(selectedRoleId.value, checkedPermissions.value)
    ElMessage.success('角色权限已保存')
    await loadRoles()
  } finally { saving.value = false }
}
async function toggleRole(r) {
  const next = r.status === 1 ? 0 : 1
  await ElMessageBox.confirm(`确定${next === 1 ? '启用' : '禁用'}角色「${r.name}」？`, '确认操作', { type: 'warning' })
  await patchAdminRoleStatus(r.id, next)
  ElMessage.success('角色状态已更新')
  await loadRoles()
}

async function loadConfigs() {
  configLoading.value = true
  try { configs.value = await getAdminConfigs() } finally { configLoading.value = false }
}
function openConfigDialog(row) {
  Object.assign(configForm, row ? { ...row } : { id: null, configKey: '', configValue: '', configDesc: '' })
  configVisible.value = true
}
async function saveConfig() {
  saving.value = true
  try {
    if (configForm.id) await updateAdminConfig(configForm.configKey, configForm)
    else await createAdminConfig(configForm)
    ElMessage.success('系统配置已保存')
    configVisible.value = false
    await loadConfigs()
  } finally { saving.value = false }
}
async function handleDeleteConfig(row) {
  await ElMessageBox.confirm(`确定删除配置「${row.configKey}」？`, '确认删除', { type: 'warning' })
  await deleteAdminConfig(row.id)
  ElMessage.success('配置已删除')
  await loadConfigs()
}

onMounted(async () => {
  loading.value = true
  try { await Promise.all([loadRoles(), loadConfigs()]) } finally { loading.value = false }
})
</script>

<style scoped>
.settings-tabs :deep(.el-tabs__header) { margin-bottom: 16px; }
.settings-layout { display: grid; grid-template-columns: 280px 1fr; gap: 16px; align-items: start; }
.role-panel, .perm-panel { padding: 16px; }
.panel-title { margin: 0 0 12px; font-size: 15px; color: var(--admin-text); }
.role-item { padding: 12px; margin-bottom: 8px; border: 1px solid var(--admin-border, #26324A); border-radius: 10px; cursor: pointer; }
.role-item.is-active { border-color: #6366F1; background: var(--ui-primary-soft, #232A4D); }
.ri-top { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.ri-top b { color: var(--admin-text); font-size: 14px; }
.ri-sub { margin-top: 6px; font-size: 12px; color: var(--text-muted-light); }
.ri-actions { margin-top: 6px; }
.perm-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
.perm-head .panel-title { margin-bottom: 0; }
.field-tip { font-size: 12px; color: var(--text-muted-light); margin: 0 0 12px; }
.perm-group { display: flex; flex-direction: column; gap: 6px; width: 100%; }
.perm-row { padding: 6px 10px; border-radius: 8px; background: var(--ui-input, #101827); border: 1px solid var(--admin-border, #26324A); }
.perm-row :deep(.el-checkbox__label) { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; color: var(--admin-text); }
.perm-code { font-size: 12px; color: var(--text-muted-light); }
.perm-path { font-size: 11px; color: var(--text-muted-light); }
@media (max-width: 900px) { .settings-layout { grid-template-columns: 1fr; } }
</style>
