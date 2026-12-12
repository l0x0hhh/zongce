// 点击时锁定学年与材料范围，检查、确认和生成 ZIP 期间拒绝重复启动。
package com.zongce.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zongce.app.data.PhotoStore
import com.zongce.app.export.ExportCheck
import com.zongce.app.export.ExportResult
import com.zongce.app.export.ZipExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class ExportState {
    object Idle : ExportState()
    data class Checking(val scope: ExportCheck.Scope) : ExportState()

    data class Review(
        val scope: ExportCheck.Scope,
        val issues: List<ExportCheck.Issue>
    ) : ExportState() {
        val blocked = ExportCheck.blocks(issues)
    }

    data class Exporting(val scope: ExportCheck.Scope, val done: Int) : ExportState()
    data class Done(val result: ExportResult, val targetYear: String) : ExportState()
    data class Error(val message: String) : ExportState()
}

class ExportViewModel(app: Application) : AndroidViewModel(app) {
    private val photoStore = PhotoStore(app)
    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    fun checkBeforeExport(scope: ExportCheck.Scope) {
        if (!_exportState.compareAndSet(ExportState.Idle, ExportState.Checking(scope))) return
        launchExport(scope, checkFirst = true)
    }

    fun confirmExport() {
        val review = _exportState.value as? ExportState.Review ?: return
        if (review.blocked) return
        if (!_exportState.compareAndSet(review, ExportState.Exporting(review.scope, 0))) return
        launchExport(review.scope, checkFirst = false)
    }

    fun resetExport() {
        val state = _exportState.value
        if (state is ExportState.Checking || state is ExportState.Exporting) return
        _exportState.compareAndSet(state, ExportState.Idle)
    }

    private fun launchExport(scope: ExportCheck.Scope, checkFirst: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (checkFirst) {
                    val issues = ExportCheck.run(scope, photoStore::exists)
                    if (issues.isNotEmpty()) {
                        _exportState.value = ExportState.Review(scope, issues)
                        return@launch
                    }
                    _exportState.value = ExportState.Exporting(scope, 0)
                }
                val result = ZipExporter.export(getApplication(), scope.items, scope.targetYear) { done, _ ->
                    _exportState.value = ExportState.Exporting(scope, done)
                }
                _exportState.value = ExportState.Done(result, scope.targetYear)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _exportState.value = ExportState.Error(e.message ?: "请检查照片和设备剩余空间后重试")
            }
        }
    }
}
