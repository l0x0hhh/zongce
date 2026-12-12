// 备份任务随导出页保留，恢复必须等用户核对预览后才能写入本机。
package com.zongce.app.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zongce.app.data.BackupRepository
import com.zongce.app.data.BackupSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal sealed interface BackupState {
    data object Options : BackupState
    data object Picking : BackupState
    data object Writing : BackupState
    data object Checking : BackupState
    data object Merging : BackupState
    class Review(val summary: BackupSummary) : BackupState {
        val approval = CompletableDeferred<Unit>()
    }
    data class Result(val title: String, val message: String) : BackupState
}

internal class BackupViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = BackupRepository(app)
    private var task: Job? = null
    var state by mutableStateOf<BackupState>(BackupState.Options)
        private set
    var expanded by mutableStateOf(false)
        private set

    fun open() {
        expanded = true
    }

    fun dismiss() {
        expanded = false
        when (state) {
            is BackupState.Review, BackupState.Checking -> task?.cancel()
            // 写入开始后只收起界面，避免中途留下残缺的目标文件。
            BackupState.Writing, BackupState.Merging, BackupState.Picking -> return
            else -> Unit
        }
        state = BackupState.Options
    }

    fun leavePage() {
        if (state is BackupState.Review || state == BackupState.Checking) dismiss()
    }

    fun pick(launchPicker: () -> Unit) {
        if (state != BackupState.Options || !expanded) return
        state = BackupState.Picking
        try {
            launchPicker()
        } catch (_: RuntimeException) {
            state = BackupState.Result("无法选择文件", "请检查系统文件管理器是否可用，再试一次")
        }
    }

    fun onDocument(uri: Uri?, create: Boolean) {
        if (state != BackupState.Picking) return
        if (uri == null) {
            state = BackupState.Options
            return
        }
        state = if (create) BackupState.Writing else BackupState.Checking
        task = viewModelScope.launch {
            try {
                val result = if (create) {
                    val summary = withContext(Dispatchers.IO) { repository.backup(uri) }
                    BackupState.Result(
                        "备份已保存",
                        "已备份 ${summary.records} 条记录、${summary.photos} 张原图，请妥善保管 .jicun 文件"
                    )
                } else reviewAndRestore(uri)
                ensureActive()
                state = result
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // 取消后旧的阻塞读取仍可能抛出 IO 异常，不能覆盖用户新选文件的进度。
                ensureActive()
                state = when (state) {
                    BackupState.Writing -> BackupState.Result(
                        "备份未完成", "请检查原图是否齐全、保存位置是否可写以及剩余空间，再重新备份"
                    )
                    BackupState.Merging -> BackupState.Result(
                        "恢复未完成", "请检查本机剩余空间，再重新选择备份文件"
                    )
                    else -> BackupState.Result(
                        "无法读取备份", "请选择完整的暨存 .jicun 备份，检查文件读取权限和本机剩余空间"
                    )
                }
            }
        }
    }

    fun confirm() {
        val review = state as? BackupState.Review ?: return
        state = BackupState.Merging
        review.approval.complete(Unit)
    }

    // 预览与清理在同一个 IO 作用域内，取消、切页或销毁 ViewModel 都会释放暂存文件。
    private suspend fun reviewAndRestore(uri: Uri): BackupState.Result = withContext(Dispatchers.IO) {
        val preview = repository.preview(uri)
        val summary = try {
            val review = BackupState.Review(preview.summary)
            if (review.summary.records == 0) {
                return@withContext BackupState.Result(
                    "没有新记录", "新增 0 条，跳过 ${review.summary.skipped} 条重复记录"
                )
            }
            withContext(Dispatchers.Main.immediate) {
                ensureActive()
                state = review
            }
            review.approval.await()
            repository.restore(preview)
        } finally {
            preview.close()
        }
        BackupState.Result(
            "恢复完成",
            "新增 ${summary.records} 条记录、${summary.photos} 张照片，跳过 ${summary.skipped} 条重复记录"
        )
    }
}
