// 保存状态绑定录入会话，写入、删除与备份共用互斥锁，避免并发操作误删照片。
// 由原 AppViewModel 按功能域拆出（见 docs/design/architecture-refactor-step1-vm-split.md）：
// 删除相关的一切（RecordDeletion、YearDeletePromptGate、deleting、deleteMessages）都内聚在本类，
// 不跨 VM 拆散 —— 闸门状态分裂正是 v1.4.0 之前出竞态的重灾区。
package com.zongce.app.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zongce.app.core.AcademicYear
import com.zongce.app.data.AchievementYearStore
import com.zongce.app.data.AppDatabase
import com.zongce.app.data.AwardRecord
import com.zongce.app.data.PhotoStore
import com.zongce.app.data.RecordDeletion
import com.zongce.app.data.RecordSave
import com.zongce.app.data.RecordWithPhotos
import com.zongce.app.data.YearDeletePromptGate
import com.zongce.app.data.recordWrites
import com.zongce.app.widget.WidgetRefresh
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

data class RecordSaveState(val session: String, val saving: Boolean, val error: String? = null)

/**
 * 导出后「删除这一学年？」的询问内容。
 * 数字在弹出那一刻实时算出来 —— 用户可能在导出生效后又删了几条，展示旧数字会误导。
 */
data class YearDeletePrompt(
    val year: String,
    val recordCount: Int,
    val photoCount: Int
)

class RecordViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = AppDatabase.get(app).awardDao()
    private val photoStore = PhotoStore(app)
    private val saver = RecordSave(
        dao = dao,
        deleteFiles = { photoStore.deleteAll(it) },
        onCleanupFailure = { Log.w("RecordSave", "无法清理未引用的照片，已保留文件", it) }
    )

    /**
     * 删除的唯一入口。单条 / 多选 / 整个学年三条路径都只经过它 ——
     * 「先删库、再按删除后的库态重查引用、只删 0 引用文件」这条顺序铁律由它独占实现，
     * 任何地方都不许再手写 `if (photoReferenceCount(...) <= 1) photoStore.delete(...)`。
     */
    private val deletion = RecordDeletion(
        deleteRows = { ids -> dao.deleteRecordsAndPhotos(ids) },
        referenceCount = { name -> dao.photoReferenceCount(name) },
        deleteFiles = { names -> photoStore.deleteAll(names) }
    )

    /** 全部记录（含照片），按获奖时间升序 */
    val items: StateFlow<List<RecordWithPhotos>> = dao.allWithPhotos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 拍照/选图后暂存的 uri，进录入页 */
    private val _pendingUris = MutableStateFlow<List<Uri>>(emptyList())
    val pendingUris: StateFlow<List<Uri>> = _pendingUris.asStateFlow()

    fun setPendingUris(uris: List<Uri>) {
        _pendingUris.value = uris
    }

    fun clearPending() {
        _pendingUris.value = emptyList()
    }

    /**
     * 取某张照片的原图文件，给 UI 显示缩略图用。
     * UI 一律走这里 —— Composable 不要再自己构造 PhotoStore（那会绕过 ViewModel
     * 并拿 Activity Context 去建数据层对象）。
     */
    fun photoFile(fileName: String): File = photoStore.photoFile(fileName)

    suspend fun loadRecord(id: Long): RecordWithPhotos? = dao.byId(id)

    private val _saveState = MutableStateFlow<RecordSaveState?>(null)
    val saveState: StateFlow<RecordSaveState?> = _saveState.asStateFlow()

    @Volatile
    private var savedSession: String? = null

    /** 点击时立即占用保存状态。页面重建可以继续观察，同一会话成功后不再重复提交。 */
    fun saveRecord(
        session: String,
        record: AwardRecord,
        newUris: List<Uri>,
        removedIds: List<Long>
    ) {
        val previous = _saveState.value
        if (previous?.saving == true || savedSession == session) return
        if (!_saveState.compareAndSet(previous, RecordSaveState(session, saving = true))) return
        val sources = newUris.toList()
        val removed = removedIds.toList()
        viewModelScope.launch(Dispatchers.IO) {
            val error = try {
                recordWrites.withLock {
                    saver.save(record, sources, removed) { photoStore.import(getApplication(), it) }
                    savedSession = session
                    WidgetRefresh.refresh(getApplication())
                }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: RecordSave.ImportFailure) {
                "第 ${e.number} 张新增照片导入失败，本次未保存，请重新选择照片或检查手机剩余空间"
            } catch (_: NoSuchElementException) {
                "这条记录已被删除，请返回记录页查看"
            } catch (e: Exception) {
                Log.w("RecordSave", "保存失败", e)
                "未能保存记录，请检查手机剩余空间后重试"
            }
            _saveState.value = RecordSaveState(session, saving = false, error = error)
        }
    }

    fun consumeSave(session: String) {
        val current = _saveState.value ?: return
        if (current.session == session && !current.saving) _saveState.compareAndSet(current, null)
    }

    // ---------- 多选态（成果页，P0-1）----------
    //
    // 放在 ViewModel 而不是 rememberSaveable：RecordWithPhotos 不可序列化，
    // 进 SavedStateHandle 还要额外转换；而「删除进行中」要能跨重组存活并把按钮置成 loading，
    // 这个状态本来就得在 VM 里。

    private val _selectionMode = MutableStateFlow(false)
    val selectionMode: StateFlow<Boolean> = _selectionMode.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    /** 删除执行中：确认按钮转圈 + 禁用（不做全屏进度条）。 */
    private val _deleting = MutableStateFlow(false)
    val deleting: StateFlow<Boolean> = _deleting.asStateFlow()

    /**
     * 删除结果提示（Toast 文案）。
     * extraBufferCapacity=1 + replay=0：best-effort，UI 不在前台就丢，绝不堆积补播 ——
     * 用户回到 App 时看到三条"已删除"的历史 Toast 比没有反馈更糟。
     */
    private val _deleteMessages = MutableSharedFlow<String>(extraBufferCapacity = 1, replay = 0)
    val deleteMessages: SharedFlow<String> = _deleteMessages.asSharedFlow()

    /** 进入多选模式（标题行「选择」）。进入即清空上一轮选择集。 */
    fun enterSelectionMode() {
        _selectedIds.value = emptySet()
        _selectionMode.value = true
    }

    /** 退出多选模式（标题行「取消」/ 返回键 / 删除成功后）。 */
    fun exitSelectionMode() {
        _selectedIds.value = emptySet()
        _selectionMode.value = false
    }

    /** 切学年时调用：选择集的意义是"当前学年里的几条"，跨学年留着会让人误删。 */
    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun toggleSelected(id: Long) {
        val current = _selectedIds.value
        _selectedIds.value = if (id in current) current - id else current + id
    }

    /** 全选：scope 由 UI 传入（当前学年可见列表），VM 不猜范围。 */
    fun selectAll(ids: List<Long>) {
        _selectedIds.value = ids.toSet()
    }

    /** 执行删除前重新读库，用户可能刚刚给这条记录添加了照片。 */
    fun deleteRecord(item: RecordWithPhotos) = launchDeletion {
        listOfNotNull(dao.byId(item.record.id))
    }

    fun deleteSelected(ids: List<Long>) {
        if (ids.isEmpty()) return
        val selected = ids.toSet()
        launchDeletion(onSuccess = ::exitSelectionMode) {
            dao.allWithPhotos().first().filter { it.record.id in selected }
        }
    }

    /** 学年删除范围在实际执行时重新计算，只认合法且明确归属的记录。 */
    fun deleteYear(year: String) = launchDeletion(
        onFailure = yearDeleteGate::allowRetry,
        onFinished = ::dismissYearDelete
    ) {
        AcademicYear.inYear(dao.allWithPhotos().first(), year) { it.record.awardDate }
    }

    private fun launchDeletion(
        onSuccess: () -> Unit = {},
        onFailure: () -> Unit = {},
        onFinished: () -> Unit = {},
        load: suspend () -> List<RecordWithPhotos>
    ) {
        if (!_deleting.compareAndSet(false, true)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                recordWrites.withLock {
                    val records = load()
                    if (records.isNotEmpty()) {
                        reportDeletion(deletion.delete(records))
                        WidgetRefresh.refresh(getApplication())
                    }
                }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportDeletionFailure(e)
                onFailure()
            } finally {
                onFinished()
                _deleting.value = false
            }
        }
    }

    /** 删除成功的用户可见文案；个别文件删除失败不影响成功文案，只留一条日志。 */
    private fun reportDeletion(outcome: RecordDeletion.Outcome) {
        if (outcome.failedFiles.isNotEmpty()) {
            Log.w(DELETION_TAG, "照片文件删除失败（记录已删除，残留孤儿文件）：${outcome.failedFiles}")
        }
        // M 用「随记录一起删掉的 photo 行数」：它与被删记录一一对应，用户能自己验算；
        // 实际删掉的文件数（会因跨学年共用而更少）只进日志。
        _deleteMessages.tryEmit("已删除 ${outcome.recordCount} 条记录 · ${outcome.photoRowCount} 张照片")
    }

    private fun reportDeletionFailure(error: Exception) {
        Log.w(DELETION_TAG, "删除失败，数据未改动：${error.message}")
        _deleteMessages.tryEmit(DELETE_FAILED_MESSAGE)
    }

    /**
     * 学年偏好写入队列。
     *
     * 为什么需要它，而不是每次点击直接起一个 IO 协程：Dispatchers.IO 是多线程池，
     * 连续点两个学年 chip 时，两次「写盘」的执行顺序没有保证。坏交错下后点的先执行、
     * 先点的后执行，最终落盘的反而是先点的那个 ——
     * 表现为「我明明选的是最后点的学年，重开 App 却回到之前那个」（v1.3.6 修过的并发坑）。
     *
     * 单消费者队列把写入串行化，且严格按入队顺序（= 点击顺序）执行，
     * 保证最后一次点击的最后生效。UNLIMITED 容量避免连点时溢出丢事件。
     */
    private val achievementYearRequests = Channel<String>(Channel.UNLIMITED)

    init {
        // 队列的唯一消费者：挂在 viewModelScope 下，随 ViewModel 销毁而取消，
        // 不需要另外管理生命周期。receive() 在队列空时挂起，取消时抛
        // CancellationException 正常退出。
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                val year = achievementYearRequests.receive()
                // App 学年只影响成果页，桌面组件使用自己的 WidgetYearStore。
                AchievementYearStore.set(getApplication(), year)
            }
        }
    }

    /**
     * 成果页选中了学年：写进成果页自己的学年偏好（杀 App 重开仍停在同一个学年）。
     * 只负责入队，实际写盘由上面的消费者在 IO 线程串行完成。
     */
    fun saveAchievementYear(year: String) {
        achievementYearRequests.trySend(year)
    }

    /**
     * 成果页的初始学年：查一次库算学年列表，再读偏好做回落。
     * 不能拿 UI 已有的 items 来算 years（StateFlow 首帧是空列表，
     * yearsOf 又永远包含当前学年），否则存储里的学年会被误判成"已不存在"而错误回落。
     */
    suspend fun initialAchievementYear(requestedYear: String? = null): String = withContext(Dispatchers.IO) {
        val years = AcademicYear.yearsOf(dao.awardDates())
        if (requestedYear != null) requestedYear.takeIf { it in years } ?: AcademicYear.LABEL
        else AchievementYearStore.current(getApplication(), years)
    }

    // ---------- 导出后删除的 pending 状态机（P0-4 / P0-5）----------

    private val _yearDeletePrompt = MutableStateFlow<YearDeletePrompt?>(null)
    val yearDeletePrompt: StateFlow<YearDeletePrompt?> = _yearDeletePrompt.asStateFlow()

    /**
     * 闸门本身是纯 Kotlin 的（见 [YearDeletePromptGate]）：它只管"该不该问"，
     * 三个状态**只活在内存里**，绝不进 SharedPreferences / SavedStateHandle。
     * 这是刻意的：删除是不可逆动作，"没得到用户明确确认就删"是绝对不能犯的错。
     * 代价是进程被杀（用户在分享面板里划掉 App）后冷启动不弹不删 ——
     * 少一次便利，换一条硬保证。
     */
    private val yearDeleteGate = YearDeletePromptGate { year -> launchYearPrompt(year) }

    /** 点「分享材料包」时调用（由 MainActivity 从 ExportScreen 的 onShareYear 回调接进来）。 */
    fun markShared(year: String) {
        yearDeleteGate.markShared(year)
    }

    /**
     * ActivityResultLauncher 回调 与 ON_RESUME 兜底**共用这一个函数**。
     *
     * 为什么两条路径都要：部分 ROM 的 chooser 不回填 ActivityResult，只用 launcher
     * 就永远不弹；只用生命周期又无法区分"分享前的一次普通 resume"。
     * 二者必须调同一个幂等函数，否则会各弹一次。
     */
    fun onReturnedFromShare() {
        // 删除进行中时不问：此刻没有可问的东西，问了也只会和正在跑的删除打架。
        if (_deleting.value) return
        yearDeleteGate.onReturnedFromShare()
    }

    /**
     * 闸门放行后：查库算这一学年的条数与照片数，再落到 [_yearDeletePrompt]。
     * 数字在弹出这一刻实时算 —— 用户在导出生效后可能又删了几条，展示旧数字会误导。
     */
    private fun launchYearPrompt(year: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val all = runCatching { dao.allWithPhotos().first() }.getOrNull() ?: return@launch
            val records = AcademicYear.inYear(all, year) { it.record.awardDate }
            if (records.isEmpty()) {
                // 该学年已经没有记录了（用户在分享前就删干净了）：没有可问的东西。
                yearDeleteGate.dismiss()
                return@launch
            }
            _yearDeletePrompt.value =
                YearDeletePrompt(year, records.size, records.sumOf { it.photos.size })
        }
    }

    fun confirmYearDelete() {
        val year = _yearDeletePrompt.value?.year ?: return
        // 弹窗保留在屏幕上：删除期间确认按钮转圈并禁用，删完由 deleteYear 统一收掉。
        deleteYear(year)
    }

    fun dismissYearDelete() {
        _yearDeletePrompt.value = null
        yearDeleteGate.dismiss()
    }

    /**
     * 清掉导出后删除的 pending 状态与闸门（由 MainActivity 在「导出其他学年 / 重新开始」时
     * 与 ExportViewModel.resetExport() 组合调用）。
     * 拆自原 AppViewModel.resetExport() 的删除域部分：ExportViewModel 不该知道删除域的存在。
     */
    fun resetYearDeletePrompt() {
        _yearDeletePrompt.value = null
        yearDeleteGate.reset()
    }

    private companion object {
        /** 删除失败的日志单独一个 tag：它与更新检查是两条完全无关的链路。 */
        const val DELETION_TAG = "RecordDeletion"

        /** 删除失败的用户可见文案。文件全部幸存，所以文案必须说清"数据未改动"。 */
        const val DELETE_FAILED_MESSAGE = "删除失败，数据未改动"
    }
}
