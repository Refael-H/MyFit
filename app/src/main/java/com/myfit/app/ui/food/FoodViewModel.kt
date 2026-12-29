package com.myfit.app.ui.food

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.myfit.app.MyFitApp
import com.myfit.app.ai.EstimateException
import com.myfit.app.ai.FoodItem
import com.myfit.app.ai.MealEstimate
import com.myfit.app.ai.MealItems
import com.myfit.app.ai.MealAis
import com.myfit.app.data.FoodEntry
import com.myfit.app.data.SavedMeal
import com.myfit.app.domain.MealType
import com.myfit.app.ui.fmt1
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.max
import kotlin.math.roundToInt

data class EstimateUi(
    val busy: Boolean = false,
    val result: MealEstimate? = null,
    val error: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class FoodViewModel(private val app: MyFitApp) : ViewModel() {
    private val repo = app.repo

    private val _day = MutableStateFlow(LocalDate.now().toEpochDay())
    val day: StateFlow<Long> = _day.asStateFlow()

    val entries: StateFlow<List<FoodEntry>> =
        _day.flatMapLatest { repo.foodFor(it) }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val saved: StateFlow<List<SavedMeal>> = repo.savedMeals.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _meal = MutableStateFlow(MealType.forHour(LocalTime.now().hour))
    val meal: StateFlow<MealType> = _meal.asStateFlow()

    private val _estimate = MutableStateFlow(EstimateUi())
    val estimate: StateFlow<EstimateUi> = _estimate.asStateFlow()

    private val _photo = MutableStateFlow<ImageBitmap?>(null)
    val photo: StateFlow<ImageBitmap?> = _photo.asStateFlow()
    private var photoJpeg: ByteArray? = null

    fun shiftDay(by: Int) {
        _day.value = minOf(_day.value + by, LocalDate.now().toEpochDay())
    }

    fun setMeal(m: MealType) {
        _meal.value = m
    }

    /** Loads a photo, scales it down (long side ≤ 1568 px) and keeps it as JPEG for the AI. */
    fun setPhoto(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val (bitmap, bytes) = withContext(Dispatchers.IO) { loadScaled(context, uri) }
                photoJpeg = bytes
                _photo.value = bitmap.asImageBitmap()
            } catch (e: Exception) {
                _estimate.update { it.copy(error = "Couldn't open that photo.") }
            }
        }
    }

    fun clearPhoto() {
        photoJpeg = null
        _photo.value = null
    }

    fun estimate(description: String) {
        val key = app.settings.apiKey.value
        if (key.isBlank()) {
            _estimate.value = EstimateUi(error = "Add an AI key on the Profile tab first.")
            return
        }
        if (description.isBlank() && photoJpeg == null) {
            _estimate.value = EstimateUi(error = "Describe the meal or add a photo.")
            return
        }
        _estimate.value = EstimateUi(busy = true)
        viewModelScope.launch {
            _estimate.value = try {
                val p = app.settings.provider.value
                EstimateUi(result = MealAis.create(p, key, app.settings.models.value[p]).estimate(description, photoJpeg))
            } catch (e: EstimateException) {
                EstimateUi(error = e.message)
            } catch (e: Exception) {
                EstimateUi(error = "Something went wrong: ${e.message}")
            }
        }
    }

    fun removeItem(index: Int) {
        _estimate.update { s ->
            val r = s.result ?: return@update s
            val items = r.items.filterIndexed { i, _ -> i != index }
            s.copy(result = if (items.isEmpty()) null else r.copy(items = items))
        }
    }

    /** Scales the whole estimate, e.g. 0.5 if you only ate half. */
    fun scale(factor: Float) {
        _estimate.update { s ->
            val r = s.result ?: return@update s
            s.copy(result = r.copy(items = r.items.map { MealItems.scale(it, factor) }))
        }
    }

    private val _loggedCount = MutableStateFlow(0)

    /** Goes up each time a meal is added, so the screen can clear its text box. */
    val loggedCount: StateFlow<Int> = _loggedCount.asStateFlow()

    fun discardEstimate() {
        _estimate.value = EstimateUi()
        clearPhoto()
    }

    fun logEstimate(title: String, alsoSave: Boolean) {
        val r = _estimate.value.result ?: return
        val details = MealItems.format(r.items)
        val name = title.ifBlank { r.title }
        viewModelScope.launch {
            repo.addFood(entry(name, details, r.kcal, r.proteinG, r.carbsG, r.fatG))
            if (alsoSave) {
                repo.saveMeal(SavedMeal(title = name, details = details, kcal = r.kcal, proteinG = r.proteinG, carbsG = r.carbsG, fatG = r.fatG, createdAt = System.currentTimeMillis()))
            }
            discardEstimate()
            _loggedCount.value++
        }
    }

    fun logManual(title: String, kcal: Int, protein: Float, carbs: Float, fat: Float) {
        viewModelScope.launch { repo.addFood(entry(title.ifBlank { "Food" }, "", kcal, protein, carbs, fat)) }
    }

    private val _draft = MutableStateFlow<FoodEntry?>(null)

    /** A past food line copied into manual entry, waiting to be shown there. */
    val draft: StateFlow<FoodEntry?> = _draft.asStateFlow()

    /** Copies a logged line into manual entry and moves to today, so it is added as a new entry for today. */
    fun copyToManual(e: FoodEntry) {
        _day.value = LocalDate.now().toEpochDay()
        _draft.value = e
    }

    fun draftShown() {
        _draft.value = null
    }

    fun logSaved(meal: SavedMeal) {
        viewModelScope.launch { repo.addFood(entry(meal.title, meal.details, meal.kcal, meal.proteinG, meal.carbsG, meal.fatG)) }
    }

    fun saveEntryAsFavorite(e: FoodEntry) {
        viewModelScope.launch {
            repo.saveMeal(SavedMeal(title = e.title, details = e.details, kcal = e.kcal, proteinG = e.proteinG, carbsG = e.carbsG, fatG = e.fatG, createdAt = System.currentTimeMillis()))
        }
    }

    /** Saves an edited meal; its totals are the sum of its items. */
    fun updateEntry(e: FoodEntry, title: String, items: List<FoodItem>) {
        val m = MealEstimate(title.ifBlank { e.title }, items, "")
        viewModelScope.launch {
            repo.updateFood(
                e.copy(
                    title = m.title, details = MealItems.format(items), kcal = m.kcal,
                    proteinG = round1(m.proteinG), carbsG = round1(m.carbsG), fatG = round1(m.fatG),
                )
            )
        }
    }

    fun deleteEntry(e: FoodEntry) {
        viewModelScope.launch { repo.deleteFood(e.id) }
    }

    fun deleteSaved(m: SavedMeal) {
        viewModelScope.launch { repo.deleteSavedMeal(m.id) }
    }

    private fun entry(title: String, details: String, kcal: Int, p: Float, c: Float, f: Float) = FoodEntry(
        epochDay = _day.value, meal = _meal.value, title = title, details = details,
        kcal = kcal, proteinG = round1(p), carbsG = round1(c), fatG = round1(f), createdAt = System.currentTimeMillis(),
    )

    private fun round1(x: Float) = fmt1(x).toFloat()

    private fun loadScaled(context: Context, uri: Uri): Pair<Bitmap, ByteArray> {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val scale = 1568f / max(w, h)
            if (scale < 1f) decoder.setTargetSize((w * scale).roundToInt(), (h * scale).roundToInt())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return bitmap to out.toByteArray()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { FoodViewModel(this[APPLICATION_KEY] as MyFitApp) }
        }
    }
}
