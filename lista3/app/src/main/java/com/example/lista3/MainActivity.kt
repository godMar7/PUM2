package com.example.lista3

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable

//1.1 dane
data class FileItem(val id: Int, val name: String, val sizeMb: Int)
enum class Status(val label: String) { WAITING("Oczekuje"), DOWNLOADING("Pobieranie"), DONE("Zakończono"), CANCELED("Anulowano") } // 3.1
data class FileState(val file: FileItem, val progress: Int = 0, val status: Status = Status.WAITING) // 3.1 (start: 0% i Oczekuje)
data class UiState(val files: List<FileState>)
data class AppEvent(val id: Int, val message: String) // 5.1

//1.2 Repozytorium (bez zależności od UI)
class DownloadRepository {
    val files = listOf(FileItem(1, "Film.mp4", 700), FileItem(2, "Muzyka.zip", 120), FileItem(3, "Dokument.pdf", 8), FileItem(4, "Gra.apk", 350))

    // 2.1, 2.2, 2.3 zimny Flow: nic nie rrusza do collect, każdy collect liczy od 0 (brak globalnego licznika)
    fun download(fileId: Int): Flow<Int> = flow {
        emit(0)
        for (p in listOf(25, 50, 75, 100)) { delay(1000); emit(p) }
    }
}

// ViewModel
class DownloadViewModel(private val repo: DownloadRepository) : ViewModel() { // 1.3 repo przez konstruktor
    // 3.2 prywatny MutableStateFlow + publiczny tylko do odczytu
    private val _state = MutableStateFlow(UiState(repo.files.map { FileState(it) }))
    val state = _state.asStateFlow()

    // 5.2 SharedFlow: replay = 0, extraBufferCapacity = 0
    private val _events = MutableSharedFlow<AppEvent>(replay = 0, extraBufferCapacity = 0)
    val events = _events.asSharedFlow()
    val subs = _events.subscriptionCount // 6.3 faktyczna liczba odbiorców

    private var job: Job? = null // 4.2 zachowany Job
    private var currentId = -1
    private var nextEventId = 1 // 5.3 unikatowe, rosnące id w obrębie instancji VM

    // 3.3 nowe obiekty przez copy/map (bez modyfikacji w miejscu)
    private fun update(id: Int, f: (FileState) -> FileState) =
        _state.update { s -> s.copy(files = s.files.map { if (it.file.id == id) f(it) else it }) }

    // 5.2/5.3 emit() z korutyny; osobna korutyna, żeby pobieranie nigdy nie czekało na odbiorców
    private fun emitEvent(msg: String) {
        val e = AppEvent(nextEventId++, msg)
        viewModelScope.launch { _events.emit(e) }
    }

    fun start(id: Int) {
        if (job?.isActive == true) return // 4.1 ochrona przed drugim pobieraniem
        currentId = id
        job = viewModelScope.launch { // 4.2 viewModelScope -> przeżywa obrót i tło
            update(id) { it.copy(progress = 0, status = Status.DOWNLOADING) } // 4.3 start od 0%, inne pliki bez zmian
            emitEvent("Rozpoczęto pobieranie pliku $id") // 5.3
            repo.download(id).collect { p -> update(id) { it.copy(progress = p) } } // 2.3 / 3.3 zbieranie w VM
            update(id) { it.copy(status = Status.DONE) } // 3.3 wynik w stanie, niezależnie od odbiorców
            emitEvent("Zakończono pobieranie pliku $id") // 5.3
        }
    }

    fun cancel() {
        if (job?.isActive != true) return // 4.2 zakończonego nie anulujemy
        job?.cancel()
        update(currentId) { it.copy(status = Status.CANCELED) } // 4.2 zostaje ostatni procent
        emitEvent("Anulowano pobieranie pliku $currentId") // 5.3
    }

    fun testEvent() = emitEvent("Test powiadomienia") // 5.3 ta sama treść, kolejne id
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                // 1.3 viewModel() z inicjalizatorem
                Screen(viewModel { DownloadViewModel(DownloadRepository()) })
            }
        }
    }
}

@Composable
fun Screen(vm: DownloadViewModel) {
    val s by vm.state.collectAsStateWithLifecycle() // 3.2
    val subs by vm.subs.collectAsStateWithLifecycle() // 6.3
    var a by rememberSaveable { mutableStateOf(false) } // 6.4 stan dołączenia przeżywa obrót
    var b by rememberSaveable { mutableStateOf(false) }
    val busy = s.files.any { it.status == Status.DOWNLOADING } // 4.1 blokada przycisków

    Column(Modifier.safeDrawingPadding().padding(16.dp).verticalScroll(rememberScrollState())) {
        // 3.2 nazwa, rozmiar, %, wskaźnik, status; 1.3 UI tylko callbacki
        s.files.forEach { f ->
            Text("${f.file.name} (${f.file.sizeMb} MB) – ${f.progress}% – ${f.status.label}")
            LinearProgressIndicator(progress = { f.progress / 100f }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // 4.1 przyciski Pobierz / Pobierz ponownie / Anuluj
                Button(onClick = { vm.start(f.file.id) }, enabled = !busy) {
                    Text(if (f.status == Status.DONE || f.status == Status.CANCELED) "Pobierz ponownie" else "Pobierz")
                }
                Button(onClick = { vm.cancel() }, enabled = f.status == Status.DOWNLOADING) { Text("Anuluj") }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("Aktywni odbiorcy (subscriptionCount): $subs") // 6.3
        // 6.3 test aktywny dopiero gdy liczba subskrybentów zgadza się z liczbą dołączonych paneli
        Button(onClick = { vm.testEvent() }, enabled = subs == listOf(a, b).count { it }) { Text("Test powiadomienia") } // 5.3
        Receiver("Odbiorca A", vm.events, a) { a = !a } // 6.1
        Receiver("Odbiorca B", vm.events, b) { b = !b } // 6.1
    }
}

// 6.1 / 6.2 niezależny panel z własnym kolektorem
@Composable
fun Receiver(name: String, events: SharedFlow<AppEvent>, joined: Boolean, onToggle: () -> Unit) {
    var count by remember { mutableIntStateOf(0) }
    var last by remember { mutableStateOf<AppEvent?>(null) }
    val owner = LocalLifecycleOwner.current
    // 6.2 kolektor działa tylko gdy dołączony i co najmniej STARTED; wyjście z efektu = odłączenie (replay=0, więc bez nadrabiania)
    LaunchedEffect(joined) {
        if (joined) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            events.collect { count++; last = it }
        }
    }
    Column(Modifier.padding(top = 8.dp)) {
        Text(name)
        Button(onClick = onToggle) { Text(if (joined) "Opuść" else "Dołącz") }
        Text("Odebrano: $count, ostatnie: ${last?.let { "#${it.id} ${it.message}" } ?: "-"}")
    }
}