package com.kurir.spxtracker.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kurir.spxtracker.data.local.StatusKlaim
import com.kurir.spxtracker.data.repository.DeleteDropOffResult
import com.kurir.spxtracker.data.repository.DropOffRepository
import com.kurir.spxtracker.data.repository.UpdateStatusResult
import com.kurir.spxtracker.ui.model.DropOffItem
import com.kurir.spxtracker.util.DateFormatter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Filter rentang waktu untuk daftar riwayat drop-off.
 */
enum class DateFilter(val label: String) {
    SEMUA("Semua"),
    HARI_INI("Hari Ini"),
    TUJUH_HARI("7 Hari")
}

/**
 * Filter status klaim untuk memantau paket terkirim maupun yang disengketakan.
 */
enum class StatusFilter(val label: String, val status: StatusKlaim?) {
    SEMUA("Semua", null),
    TERKIRIM("Terkirim", StatusKlaim.TERKIRIM),
    DIKLAIM("Diklaim", StatusKlaim.DIKLAIM),
    BANDING_SELESAI("Banding Selesai", StatusKlaim.BANDING_SELESAI)
}

/**
 * State UI untuk layar riwayat & pencarian catatan drop-off.
 */
data class HomeUiState(
    val searchQuery: String = "",
    val selectedDateFilter: DateFilter = DateFilter.SEMUA,
    val selectedStatusFilter: StatusFilter = StatusFilter.SEMUA,
    val items: List<DropOffItem> = emptyList(),
    val totalCount: Int = 0,
    val todayCount: Int = 0,
    val claimedCount: Int = 0,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

private data class HomeFilterState(
    val searchQuery: String = "",
    val dateFilter: DateFilter = DateFilter.SEMUA,
    val statusFilter: StatusFilter = StatusFilter.SEMUA
)

private data class HomeFeedbackState(
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

private sealed interface DropOffStreamResult {
    data class Data(val items: List<DropOffItem>) : DropOffStreamResult
    data class Error(val message: String) : DropOffStreamResult
}

/**
 * ViewModel yang menghubungkan aliran data Room (riwayat, pencarian, filter, dan aksi status/hapus) ke UI Compose.
 */
class HomeViewModel(
    private val repository: DropOffRepository,
    private val clock: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val dateFilter = MutableStateFlow(DateFilter.SEMUA)
    private val statusFilter = MutableStateFlow(StatusFilter.SEMUA)
    private val feedbackState = MutableStateFlow(HomeFeedbackState())

    private val filterState = combine(
        searchQuery,
        dateFilter,
        statusFilter
    ) { query, date, status ->
        HomeFilterState(query, date, status)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val searchedStream = searchQuery
        .flatMapLatest { query ->
            repository.observeDropOffs(query)
                .map<List<DropOffItem>, DropOffStreamResult> { items ->
                    DropOffStreamResult.Data(items)
                }
                .catch {
                    emit(DropOffStreamResult.Error("Gagal memuat riwayat drop-off dari database lokal."))
                }
        }

    private val summaryStream = repository.observeLatestDropOffs()
        .catch { emit(emptyList()) }

    val uiState: StateFlow<HomeUiState> = combine(
        filterState,
        searchedStream,
        summaryStream,
        feedbackState
    ) { filters, streamResult, allItems, feedback ->
        val now = clock()
        val startOfToday = DateFormatter.startOfTodayMillis(now)
        val todayCount = allItems.count { it.droppedOffAt >= startOfToday }
        val claimedCount = allItems.count { it.statusKlaim == StatusKlaim.DIKLAIM }

        when (streamResult) {
            is DropOffStreamResult.Data -> {
                val filteredItems = applyFilters(
                    items = streamResult.items,
                    dateFilter = filters.dateFilter,
                    statusFilter = filters.statusFilter,
                    nowMillis = now
                )
                HomeUiState(
                    searchQuery = filters.searchQuery,
                    selectedDateFilter = filters.dateFilter,
                    selectedStatusFilter = filters.statusFilter,
                    items = filteredItems,
                    totalCount = allItems.size,
                    todayCount = todayCount,
                    claimedCount = claimedCount,
                    isLoading = false,
                    errorMessage = feedback.errorMessage,
                    statusMessage = feedback.statusMessage
                )
            }

            is DropOffStreamResult.Error -> HomeUiState(
                searchQuery = filters.searchQuery,
                selectedDateFilter = filters.dateFilter,
                selectedStatusFilter = filters.statusFilter,
                items = emptyList(),
                totalCount = allItems.size,
                todayCount = todayCount,
                claimedCount = claimedCount,
                isLoading = false,
                errorMessage = feedback.errorMessage ?: streamResult.message,
                statusMessage = feedback.statusMessage
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(isLoading = true)
    )

    fun onSearchQueryChange(newQuery: String) {
        searchQuery.value = newQuery
    }

    fun onDateFilterChange(filter: DateFilter) {
        dateFilter.value = filter
    }

    fun onStatusFilterChange(filter: StatusFilter) {
        statusFilter.value = filter
    }

    fun updateStatusKlaim(id: Long, newStatus: StatusKlaim) {
        viewModelScope.launch {
            when (val result = repository.updateStatusKlaim(id, newStatus)) {
                is UpdateStatusResult.Success -> {
                    feedbackState.update {
                        it.copy(
                            statusMessage = "Status paket diperbarui.",
                            errorMessage = null
                        )
                    }
                }

                is UpdateStatusResult.NotFound -> {
                    feedbackState.update {
                        it.copy(
                            errorMessage = "Catatan tidak ditemukan.",
                            statusMessage = null
                        )
                    }
                }

                is UpdateStatusResult.DatabaseError -> {
                    feedbackState.update {
                        it.copy(
                            errorMessage = result.message,
                            statusMessage = null
                        )
                    }
                }
            }
        }
    }

    fun deleteDropOff(id: Long) {
        viewModelScope.launch {
            when (val result = repository.deleteDropOff(id)) {
                is DeleteDropOffResult.Success -> {
                    feedbackState.update {
                        it.copy(
                            statusMessage = "Catatan drop-off berhasil dihapus.",
                            errorMessage = null
                        )
                    }
                }

                is DeleteDropOffResult.NotFound -> {
                    feedbackState.update {
                        it.copy(
                            errorMessage = "Catatan tidak ditemukan atau sudah dihapus.",
                            statusMessage = null
                        )
                    }
                }

                is DeleteDropOffResult.DatabaseError -> {
                    feedbackState.update {
                        it.copy(
                            errorMessage = result.message,
                            statusMessage = null
                        )
                    }
                }
            }
        }
    }

    fun clearMessages() {
        feedbackState.value = HomeFeedbackState()
    }

    private fun applyFilters(
        items: List<DropOffItem>,
        dateFilter: DateFilter,
        statusFilter: StatusFilter,
        nowMillis: Long
    ): List<DropOffItem> {
        val minTimestamp = when (dateFilter) {
            DateFilter.SEMUA -> null
            DateFilter.HARI_INI -> DateFormatter.startOfTodayMillis(nowMillis)
            DateFilter.TUJUH_HARI -> DateFormatter.startOfDaysAgoMillis(6, nowMillis)
        }
        val targetStatus = statusFilter.status

        return items.filter { item ->
            val matchesDate = minTimestamp == null || item.droppedOffAt >= minTimestamp
            val matchesStatus = targetStatus == null || item.statusKlaim == targetStatus
            matchesDate && matchesStatus
        }
    }

    companion object {
        fun factory(repository: DropOffRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
                        return HomeViewModel(repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
        }
    }
}
