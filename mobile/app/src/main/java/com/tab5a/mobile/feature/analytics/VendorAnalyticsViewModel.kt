package com.tab5a.mobile.feature.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.CancellationAnalyticsResponseDto
import com.tab5a.mobile.core.network.DishSalesRankingResponseDto
import com.tab5a.mobile.core.network.FulfillmentRevenueResponseDto
import com.tab5a.mobile.core.network.AverageOrderValueTrendResponseDto
import com.tab5a.mobile.core.network.SelloutDurationAnalyticsResponseDto
import com.tab5a.mobile.core.network.VendorAnalyticsOverviewResponseDto
import com.tab5a.mobile.data.repository.VendorAnalyticsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class AnalyticsPanelState<T>(
    val periodDays: Int = 7,
    val isLoading: Boolean = false,
    val data: T? = null,
    val errorMessage: String? = null
)

data class VendorAnalyticsUiState(
    val overviewPeriod: String = "MOM",
    val isLoadingOverview: Boolean = false,
    val overview: VendorAnalyticsOverviewResponseDto? = null,
    val overviewError: String? = null,
    val selloutDuration: AnalyticsPanelState<SelloutDurationAnalyticsResponseDto> = AnalyticsPanelState(),
    val cancellations: AnalyticsPanelState<CancellationAnalyticsResponseDto> = AnalyticsPanelState(),
    val repeatCustomerRate: AnalyticsPanelState<com.tab5a.mobile.core.network.RepeatCustomerRateResponseDto> = AnalyticsPanelState(),
    val dishRankings: AnalyticsPanelState<DishSalesRankingResponseDto> = AnalyticsPanelState(),
    val newReturningCustomers: AnalyticsPanelState<com.tab5a.mobile.core.network.NewReturningCustomersResponseDto> = AnalyticsPanelState(),
    val fulfillmentRevenue: AnalyticsPanelState<FulfillmentRevenueResponseDto> = AnalyticsPanelState(),
    val orderTiming: AnalyticsPanelState<com.tab5a.mobile.core.network.OrderTimingAnalyticsResponseDto> = AnalyticsPanelState(),
    val averageOrderValue: AnalyticsPanelState<AverageOrderValueTrendResponseDto> = AnalyticsPanelState(),
    val revenueOverTime: AnalyticsPanelState<com.tab5a.mobile.core.network.RevenueOverTimeResponseDto> = AnalyticsPanelState(),
    val revenueGranularity: String = "DAILY"
)

class VendorAnalyticsViewModel(
    private val repository: VendorAnalyticsRepository = VendorAnalyticsRepository(ApiClient.vendorAnalyticsApi)
) : ViewModel() {
    private val _uiState = MutableStateFlow(VendorAnalyticsUiState())
    val uiState: StateFlow<VendorAnalyticsUiState> = _uiState.asStateFlow()

    fun loadAll() {
        loadOverview()
        loadSelloutDurations()
        loadCancellationAnalytics()
        loadRepeatCustomerRate()
        loadDishSalesRanking()
        loadNewVsReturningCustomers()
        loadFulfillmentRevenue()
        loadOrderTiming()
        loadAverageOrderValue()
        loadRevenueOverTime()
    }

    fun reset() {
        _uiState.value = VendorAnalyticsUiState()
    }

    fun loadOverview(period: String = _uiState.value.overviewPeriod) {
        val normalized = period.uppercase()
        if (normalized != "MOM" && normalized != "YOY") return
        _uiState.update { it.copy(overviewPeriod = normalized, isLoadingOverview = true, overviewError = null) }
        viewModelScope.launch {
            try {
                val response = repository.getOverview(normalized)
                _uiState.update { state ->
                    if (state.overviewPeriod == normalized) {
                        state.copy(isLoadingOverview = false, overview = response, overviewError = null)
                    } else state
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val message = analyticsErrorMessage(exception)
                _uiState.update { state ->
                    if (state.overviewPeriod == normalized) {
                        state.copy(isLoadingOverview = false, overviewError = message)
                    } else state
                }
            }
        }
    }

    fun loadSelloutDurations(periodDays: Int = _uiState.value.selloutDuration.periodDays) {
        if (periodDays != 7 && periodDays != 30) return
        _uiState.update { state ->
            state.copy(selloutDuration = state.selloutDuration.copy(periodDays = periodDays, isLoading = true, errorMessage = null))
        }
        viewModelScope.launch {
            try {
                val response = repository.getSelloutDurations(periodDays)
                _uiState.update { state ->
                    if (state.selloutDuration.periodDays == periodDays) {
                        state.copy(selloutDuration = state.selloutDuration.copy(isLoading = false, data = response))
                    } else state
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val message = analyticsErrorMessage(exception)
                _uiState.update { state ->
                    if (state.selloutDuration.periodDays == periodDays) {
                        state.copy(selloutDuration = state.selloutDuration.copy(isLoading = false, errorMessage = message))
                    } else state
                }
            }
        }
    }

    fun loadCancellationAnalytics(periodDays: Int = _uiState.value.cancellations.periodDays) {
        if (periodDays != 7 && periodDays != 30) return
        _uiState.update { state ->
            state.copy(cancellations = state.cancellations.copy(periodDays = periodDays, isLoading = true, errorMessage = null))
        }
        viewModelScope.launch {
            try {
                val response = repository.getCancellationAnalytics(periodDays)
                _uiState.update { state ->
                    if (state.cancellations.periodDays == periodDays) {
                        state.copy(cancellations = state.cancellations.copy(isLoading = false, data = response))
                    } else state
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val message = analyticsErrorMessage(exception)
                _uiState.update { state ->
                    if (state.cancellations.periodDays == periodDays) {
                        state.copy(cancellations = state.cancellations.copy(isLoading = false, errorMessage = message))
                    } else state
                }
            }
        }
    }

    fun loadRepeatCustomerRate(periodDays: Int = _uiState.value.repeatCustomerRate.periodDays) {
        if (periodDays != 7 && periodDays != 30) return
        _uiState.update { it.copy(repeatCustomerRate = it.repeatCustomerRate.copy(periodDays = periodDays, isLoading = true, errorMessage = null)) }
        viewModelScope.launch {
            try {
                val response = repository.getRepeatCustomerRate(periodDays)
                _uiState.update { state ->
                    if (state.repeatCustomerRate.periodDays == periodDays) state.copy(repeatCustomerRate = state.repeatCustomerRate.copy(isLoading = false, data = response)) else state
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val message = analyticsErrorMessage(exception)
                _uiState.update { state ->
                    if (state.repeatCustomerRate.periodDays == periodDays) state.copy(repeatCustomerRate = state.repeatCustomerRate.copy(isLoading = false, errorMessage = message)) else state
                }
            }
        }
    }

    fun loadDishSalesRanking(periodDays: Int = _uiState.value.dishRankings.periodDays) {
        if (periodDays != 7 && periodDays != 30) return
        _uiState.update { state ->
            state.copy(dishRankings = state.dishRankings.copy(periodDays = periodDays, isLoading = true, errorMessage = null))
        }
        viewModelScope.launch {
            try {
                val response = repository.getDishSalesRanking(periodDays)
                _uiState.update { state ->
                    if (state.dishRankings.periodDays == periodDays) {
                        state.copy(dishRankings = state.dishRankings.copy(isLoading = false, data = response))
                    } else state
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val message = analyticsErrorMessage(exception)
                _uiState.update { state ->
                    if (state.dishRankings.periodDays == periodDays) {
                        state.copy(dishRankings = state.dishRankings.copy(isLoading = false, errorMessage = message))
                    } else state
                }
            }
        }
    }

    fun loadNewVsReturningCustomers(periodDays: Int = _uiState.value.newReturningCustomers.periodDays) {
        if (periodDays != 7 && periodDays != 30) return
        _uiState.update { it.copy(newReturningCustomers = it.newReturningCustomers.copy(periodDays = periodDays, isLoading = true, errorMessage = null)) }
        viewModelScope.launch {
            try {
                val response = repository.getNewVsReturningCustomers(periodDays)
                _uiState.update { state ->
                    if (state.newReturningCustomers.periodDays == periodDays) state.copy(newReturningCustomers = state.newReturningCustomers.copy(isLoading = false, data = response)) else state
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val message = analyticsErrorMessage(exception)
                _uiState.update { state ->
                    if (state.newReturningCustomers.periodDays == periodDays) state.copy(newReturningCustomers = state.newReturningCustomers.copy(isLoading = false, errorMessage = message)) else state
                }
            }
        }
    }

    fun loadFulfillmentRevenue(periodDays: Int = _uiState.value.fulfillmentRevenue.periodDays) {
        if (periodDays != 7 && periodDays != 30) return
        _uiState.update { state ->
            state.copy(fulfillmentRevenue = state.fulfillmentRevenue.copy(periodDays = periodDays, isLoading = true, errorMessage = null))
        }
        viewModelScope.launch {
            try {
                val response = repository.getFulfillmentRevenue(periodDays)
                _uiState.update { state ->
                    if (state.fulfillmentRevenue.periodDays == periodDays) {
                        state.copy(fulfillmentRevenue = state.fulfillmentRevenue.copy(isLoading = false, data = response))
                    } else state
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val message = analyticsErrorMessage(exception)
                _uiState.update { state ->
                    if (state.fulfillmentRevenue.periodDays == periodDays) {
                        state.copy(fulfillmentRevenue = state.fulfillmentRevenue.copy(isLoading = false, errorMessage = message))
                    } else state
                }
            }
        }
    }

    fun loadOrderTiming(periodDays: Int = _uiState.value.orderTiming.periodDays) {
        if (periodDays != 7 && periodDays != 30) return
        _uiState.update { it.copy(orderTiming = it.orderTiming.copy(periodDays = periodDays, isLoading = true, errorMessage = null)) }
        viewModelScope.launch {
            try {
                val response = repository.getOrderTimingAnalytics(periodDays)
                _uiState.update { state ->
                    if (state.orderTiming.periodDays == periodDays) state.copy(orderTiming = state.orderTiming.copy(isLoading = false, data = response)) else state
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val message = analyticsErrorMessage(exception)
                _uiState.update { state ->
                    if (state.orderTiming.periodDays == periodDays) state.copy(orderTiming = state.orderTiming.copy(isLoading = false, errorMessage = message)) else state
                }
            }
        }
    }

    fun loadAverageOrderValue(periodDays: Int = _uiState.value.averageOrderValue.periodDays) {
        if (periodDays != 7 && periodDays != 30) return
        _uiState.update { state ->
            state.copy(averageOrderValue = state.averageOrderValue.copy(periodDays = periodDays, isLoading = true, errorMessage = null))
        }
        viewModelScope.launch {
            try {
                val response = repository.getAverageOrderValueTrend(periodDays)
                _uiState.update { state ->
                    if (state.averageOrderValue.periodDays == periodDays) {
                        state.copy(averageOrderValue = state.averageOrderValue.copy(isLoading = false, data = response))
                    } else state
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val message = analyticsErrorMessage(exception)
                _uiState.update { state ->
                    if (state.averageOrderValue.periodDays == periodDays) {
                        state.copy(averageOrderValue = state.averageOrderValue.copy(isLoading = false, errorMessage = message))
                    } else state
                }
            }
        }
    }

    fun loadRevenueOverTime(
        periodDays: Int = _uiState.value.revenueOverTime.periodDays,
        granularity: String = _uiState.value.revenueGranularity
    ) {
        if (periodDays != 7 && periodDays != 30) return
        if (granularity !in setOf("DAILY", "WEEKLY", "MONTHLY")) return
        _uiState.update { state ->
            state.copy(
                revenueOverTime = state.revenueOverTime.copy(periodDays = periodDays, isLoading = true, errorMessage = null),
                revenueGranularity = granularity
            )
        }
        viewModelScope.launch {
            try {
                val response = repository.getRevenueOverTime(periodDays, granularity)
                _uiState.update { state ->
                    if (state.revenueOverTime.periodDays == periodDays && state.revenueGranularity == granularity) {
                        state.copy(revenueOverTime = state.revenueOverTime.copy(isLoading = false, data = response))
                    } else state
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val message = analyticsErrorMessage(exception)
                _uiState.update { state ->
                    if (state.revenueOverTime.periodDays == periodDays && state.revenueGranularity == granularity) {
                        state.copy(revenueOverTime = state.revenueOverTime.copy(isLoading = false, errorMessage = message))
                    } else state
                }
            }
        }
    }

    private fun analyticsErrorMessage(exception: Exception): String = when (exception) {
        is HttpException -> when (exception.code()) {
            401, 403 -> "You need an approved vendor account to view analytics."
            else -> "Analytics could not be loaded. Please try again."
        }
        is IOException -> "Check your connection and try again."
        else -> "Analytics could not be loaded. Please try again."
    }
}
