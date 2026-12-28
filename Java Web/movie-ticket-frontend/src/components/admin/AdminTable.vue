<template>
  <div class="admin-card">
    <div v-if="$slots.header" class="admin-card-title"><slot name="header" /></div>

    <div class="admin-toolbar">
      <slot name="toolbar" />
      <div class="admin-toolbar-spacer" />
      <el-button v-if="showRefresh" :loading="loading" @click="$emit('refresh')">
        <el-icon><Refresh /></el-icon>刷新
      </el-button>
      <el-dropdown v-if="showColumnSetting" trigger="click" :hide-on-click="false">
        <el-button>
          列显示<el-icon class="el-icon--right"><ArrowDown /></el-icon>
        </el-button>
        <template #dropdown>
          <el-dropdown-menu style="padding: 8px 12px; min-width: 160px">
            <el-checkbox
              v-for="col in columns"
              :key="col.prop"
              :model-value="isVisible(col)"
              :disabled="col.required"
              style="display: flex; margin: 4px 0"
              @change="(val) => setVisible(col, val)"
            >{{ col.label }}</el-checkbox>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
      <el-button v-if="showExport" :disabled="!data.length" @click="exportCsv">
        <el-icon><Download /></el-icon>导出
      </el-button>
      <slot name="actions" />
    </div>

    <div class="admin-table-wrap">
      <el-table
        v-loading="loading"
        :data="data"
        :row-key="rowKey"
        border
        stripe
        class="admin-table"
        :default-sort="defaultSort"
        @selection-change="(rows) => $emit('selection-change', rows)"
        @sort-change="(e) => $emit('sort-change', e)"
      >
        <el-table-column v-if="selectable" type="selection" width="46" reserve-selection />
        <el-table-column
          v-for="col in visibleColumns"
          :key="col.prop"
          :prop="col.prop"
          :label="col.label"
          :width="col.width"
          :min-width="col.minWidth"
          :fixed="col.fixed"
          :align="col.align || 'left'"
          :sortable="col.sortable ? true : false"
          :show-overflow-tooltip="col.tooltip !== false"
        >
          <template v-if="$slots[`col-${col.prop}`]" #default="scope">
            <slot :name="`col-${col.prop}`" v-bind="scope" />
          </template>
          <template v-else-if="col.formatter" #default="scope">
            {{ col.formatter(scope.row[col.prop], scope.row) }}
          </template>
        </el-table-column>
        <el-table-column v-if="$slots.operation" label="操作" :width="operationWidth" fixed="right">
          <template #default="scope"><slot name="operation" v-bind="scope" /></template>
        </el-table-column>
        <template #empty>
          <slot name="empty"><el-empty description="暂无数据" :image-size="72" /></slot>
        </template>
      </el-table>
    </div>

    <div v-if="showPagination" class="admin-pagination">
      <el-pagination
        :current-page="pageNum"
        :page-size="pageSize"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        background
        @current-change="(v) => { $emit('update:pageNum', v); $emit('change') }"
        @size-change="(v) => { $emit('update:pageSize', v); $emit('update:pageNum', 1); $emit('change') }"
      />
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'

const props = defineProps({
  data: { type: Array, default: () => [] },
  columns: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  total: { type: Number, default: 0 },
  pageNum: { type: Number, default: 1 },
  pageSize: { type: Number, default: 10 },
  rowKey: { type: String, default: 'id' },
  storageKey: { type: String, default: 'default' },
  exportName: { type: String, default: 'export' },
  selectable: { type: Boolean, default: false },
  showExport: { type: Boolean, default: true },
  showRefresh: { type: Boolean, default: true },
  showColumnSetting: { type: Boolean, default: true },
  showPagination: { type: Boolean, default: true },
  operationWidth: { type: [Number, String], default: 160 },
  defaultSort: { type: Object, default: () => ({}) }
})

defineEmits(['update:pageNum', 'update:pageSize', 'change', 'refresh', 'selection-change', 'sort-change'])

const LS_KEY = computed(() => `admin_cols_${props.storageKey}`)

function readHidden() {
  try {
    const raw = localStorage.getItem(LS_KEY.value)
    const arr = raw ? JSON.parse(raw) : []
    return Array.isArray(arr) ? arr : []
  } catch (e) {
    return []
  }
}

const hidden = ref(readHidden())

watch(LS_KEY, () => { hidden.value = readHidden() })

function isVisible(col) {
  return col.required || !hidden.value.includes(col.prop)
}

function setVisible(col, val) {
  if (col.required) return
  const next = val ? hidden.value.filter(p => p !== col.prop) : [...new Set([...hidden.value, col.prop])]
  hidden.value = next
  try { localStorage.setItem(LS_KEY.value, JSON.stringify(next)) } catch (e) { /* 隐私模式下忽略 */ }
}

const visibleColumns = computed(() => props.columns.filter(isVisible))

/** 前端 CSV 导出（UTF-8 BOM 防中文乱码）；M7 可切换为后端 Excel 接口 */
function exportCsv() {
  const cols = visibleColumns.value
  if (!cols.length || !props.data.length) {
    ElMessage.warning('没有可导出的数据')
    return
  }
  const escape = (v) => {
    if (v === null || v === undefined) return ''
    const s = String(v)
    return /[",\n\r]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s
  }
  const lines = [cols.map(c => escape(c.label)).join(',')]
  props.data.forEach(row => {
    lines.push(cols.map(c => {
      const raw = row[c.prop]
      return escape(c.formatter ? c.formatter(raw, row) : raw)
    }).join(','))
  })
  const blob = new Blob([`\ufeff${lines.join('\r\n')}`], { type: 'text/csv;charset=utf-8;' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `${props.exportName}_${new Date().toISOString().slice(0, 10)}.csv`
  a.click()
  URL.revokeObjectURL(url)
  ElMessage.success(`已导出 ${props.data.length} 条记录`)
}
</script>
