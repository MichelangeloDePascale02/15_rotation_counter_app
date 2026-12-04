package it.mdp.rotation_15

import android.annotation.SuppressLint
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.app.Activity
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.compose.runtime.saveable.listSaver
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import android.content.Context
import androidx.core.content.edit

class ThemeManager(context: Context) {
    private val prefs = context.getSharedPreferences("theme_prefs", Context.MODE_PRIVATE)

    fun isDarkTheme(): Boolean {
        return prefs.getBoolean("is_dark_theme", false)
    }

    fun setDarkTheme(enabled: Boolean) {
        prefs.edit { putBoolean("is_dark_theme", enabled) }
    }
}

val PlayerListSaver = listSaver<List<PlayerData>?, Any>(
    save = { list ->
        list?.flatMap { listOf(it.name, it.score) } ?: emptyList()
    },
    restore = { flatList ->
        if (flatList.isEmpty()) null
        else flatList.chunked(2).map {
            PlayerData(name = it[0] as String, score = it[1] as Int)
        }
    }
)
data class PlayerData(val name: String, var score: Int = 0)



class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // val systemDark = isSystemInDarkTheme()
            val appContext = LocalContext.current
            val themeManager = remember { ThemeManager(appContext) }
            var isDarkTheme by remember { mutableStateOf(themeManager.isDarkTheme()) }

            AppTheme(darkTheme = isDarkTheme) {
                RotationApp(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = {
                        isDarkTheme = !isDarkTheme
                        themeManager.setDarkTheme(isDarkTheme)
                    }
                )
            }
        }
    }
}

// ----------------------------------------------------
// TEMA MATERIAL YOU + GESTIONE ICONE STATUSBAR
// ----------------------------------------------------
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme()
        else -> lightColorScheme()
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Icone statusbar scure su tema chiaro, chiare su tema scuro
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

// ----------------------------------------------------
// APP PRINCIPALE CON TOOLBAR ED AZIONI
// ----------------------------------------------------


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RotationApp(isDarkTheme: Boolean, onToggleTheme: () -> Unit) {
    val appContext = LocalContext.current
    val view = LocalView.current
    val window = (appContext as? Activity)?.window

    val historyManager = remember { HistoryManager(appContext) }
    var historyList by remember { mutableStateOf(emptyList<CompletedGame>()) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    var playersState by rememberSaveable(stateSaver = PlayerListSaver) { mutableStateOf<List<PlayerData>?>(null) }

    // Stato Fullscreen e orientamento
    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Gestione Immersive Fullscreen
    DisposableEffect(isFullscreen, isLandscape, playersState) {
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            if (isLandscape && isFullscreen && playersState != null) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            window?.let {
                WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold) },
                actions = {
                    // Pulsante Fullscreen (mostrato solo in orizzontale durante la partita)
                    if (isLandscape && playersState != null) {
                        IconButton(onClick = { isFullscreen = !isFullscreen }) {
                            Text(if (isFullscreen) "↙↗" else "⛶", fontSize = 20.sp)
                        }
                    }
                    // Pulsante Storico
                    IconButton(onClick = {
                        historyList = historyManager.getHistory()
                        showHistoryDialog = true
                    }) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = stringResource(R.string.history)
                        )
                    }
                    // Pulsante Cambio Tema
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                            contentDescription = stringResource(R.string.toggle_theme)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (playersState == null) {
                SetupScreen(onStartGame = { playersState = it })
            } else {
                GameScreen(
                    playersList = playersState!!,
                    onNewGame = {
                        isFullscreen = false // Ripristina barre al termine della partita
                        playersState = null
                    }
                )
            }
        }
    }

    if (showHistoryDialog) {
        HistoryDialog(
            history = historyList,
            onDismiss = { showHistoryDialog = false },
            onClear = {
                historyManager.clearHistory()
                historyList = emptyList()
            }
        )
    }
}
// ----------------------------------------------------
// SCHERMATA SETUP GIOCATORI
// ----------------------------------------------------
@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun SetupScreen(onStartGame: (List<PlayerData>) -> Unit) {
    val context = LocalContext.current // <-- Ricava il contesto qui
    var playerCount by remember { mutableIntStateOf(2) }
    val playerNames = remember { mutableStateListOf("", "", "", "") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding() // Riserva lo spazio per la tastiera (IME)
            .verticalScroll(rememberScrollState()) // Permette lo scorrimento se lo spazio si riduce
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(stringResource(R.string.new_game), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            OutlinedButton(onClick = { if (playerCount > 1) playerCount-- }) { Text("-") }
            Text(stringResource(R.string.players_count,playerCount), fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
            OutlinedButton(onClick = { if (playerCount < 4) playerCount++ }) { Text("+") }
        }

        Spacer(modifier = Modifier.height(16.dp))

        for (i in 0 until playerCount) {
            val defaultName = stringResource(R.string.player_default_name, i + 1)
            OutlinedTextField(
                value = playerNames[i],
                onValueChange = { playerNames[i] = it },
                label = { Text(stringResource(R.string.player_name_label, i + 1)) },
                placeholder = { Text(defaultName) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                val list = (0 until playerCount).map { i ->
                    val defaultName = context.getString(R.string.player_default_name, i + 1)
                    PlayerData(playerNames[i].trim().ifEmpty { defaultName })
                }
                onStartGame(list)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text(stringResource(R.string.start_game))
        }
    }
}

// ----------------------------------------------------
// DISEGNO PALLINA BILIARDO 3D
// ----------------------------------------------------
@Composable
fun PoolBall(number: Int, modifier: Modifier = Modifier, textSize: Int = 24) {
    val ballColor = when (number % 8) {
        1 -> Color(0xFFFFC107) // Gialla
        2 -> Color(0xFF1976D2) // Blu
        3 -> Color(0xFFD32F2F) // Rossa
        4 -> Color(0xFF7B1FA2) // Viola
        5 -> Color(0xFFF57C00) // Arancione
        6 -> Color(0xFF388E3C) // Verde
        7 -> Color(0xFF795548) // Marrone
        0 -> Color(0xFF212121) // Nera (8)
        else -> Color.Gray
    }
    val isStripe = number > 8

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2
            val center = Offset(size.width / 2, size.height / 2)

            val clipPath = Path().apply {
                addOval(Rect(center, radius))
            }

            clipPath(clipPath) {
                drawCircle(
                    color = if (isStripe) Color(0xFFF5F5F5) else ballColor,
                    radius = radius,
                    center = center
                )

                if (isStripe) {
                    val stripeHeight = size.height * 0.52f
                    drawRect(
                        color = ballColor,
                        topLeft = Offset(0f, (size.height - stripeHeight) / 2),
                        size = Size(size.width, stripeHeight)
                    )
                }

                drawCircle(
                    color = Color.White,
                    radius = radius * 0.45f,
                    center = center
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.45f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.5f)
                        ),
                        center = Offset(size.width * 0.3f, size.height * 0.3f),
                        radius = radius * 1.2f
                    ),
                    radius = radius,
                    center = center
                )
            }
        }

        if (number in 1..15) {
            Text(
                text = "$number",
                color = Color.Black,
                fontWeight = FontWeight.Bold,
                fontSize = textSize.sp
            )
        }
    }
}

// ----------------------------------------------------
// SCHERMATA DI GIOCO PRINCIPALE
// ----------------------------------------------------
@Composable
fun GameScreen(playersList: List<PlayerData>, onNewGame: () -> Unit) {
    val context = LocalContext.current
    var remainingBalls by rememberSaveable { mutableStateOf((1..15).toList()) }
    var players by rememberSaveable(stateSaver = PlayerListSaver) {
        mutableStateOf(playersList)
    }
    var activeDialog by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }

    val targetBall = remainingBalls.minOrNull()

    // Rilevamento orientamento
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Card Pallina Target
    val targetCard: @Composable () -> Unit = {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(R.string.target_ball_header), style = MaterialTheme.typography.labelMedium)

                Spacer(modifier = Modifier.height(8.dp))

                if (targetBall != null) {
                    PoolBall(number = targetBall, modifier = Modifier.size(100.dp), textSize = 32)
                } else {
                    Text(stringResource(R.string.table_cleared), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(stringResource(R.string.remaining_balls, remainingBalls.size), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    // Lista Giocatori
    val playerList: @Composable (Modifier) -> Unit = { modifier ->
        LazyColumn(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(players ?: emptyList()) { index, player ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .padding(12.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(player.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.points, player.score), style = MaterialTheme.typography.titleLarge)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    players = players!!.toMutableList().also { list ->
                                        list[index] = player.copy(score = player.score - 3)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text("-3", style = MaterialTheme.typography.titleLarge)
                            }
                            OutlinedButton(
                                onClick = { activeDialog = Pair(index, false) },
                                enabled = remainingBalls.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Text("-", style = MaterialTheme.typography.titleLarge)
                            }
                            Button(
                                onClick = { activeDialog = Pair(index, true) },
                                enabled = remainingBalls.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Text("+", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        }
    }

    // Pulsanti d'azione inferiori
    val actionButtons: @Composable () -> Unit = {
        Column {
            Button(
                onClick = { onNewGame() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text(stringResource(R.string.cancel_game), fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    HistoryManager(context).saveGame(players!!)
                    onNewGame()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text(stringResource(R.string.end_and_new_game), fontWeight = FontWeight.Bold)
            }
        }
    }

    // Struttura responsive del Layout
    if (isLandscape) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Metà Sinistra: Palla target centrata
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                targetCard()
            }

            // Metà Destra: Lista scrollabile + Pulsanti
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                playerList(Modifier.weight(1f).fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                actionButtons()
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            targetCard()
            Spacer(modifier = Modifier.height(8.dp))
            playerList(Modifier.weight(1f).fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            actionButtons()
        }
    }

    // Dialog selezione palline
    activeDialog?.let { (playerIndex, isAddition) ->
        AlertDialog(
            onDismissRequest = { activeDialog = null },
            title = {
                Text(
                    text = if (isAddition) stringResource(R.string.select_ball_add)
                    else stringResource(R.string.select_ball_sub)
                )
            },
            text = {
                if (remainingBalls.isEmpty()) {
                    Text(stringResource(R.string.all_balls_removed))
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.heightIn(max = 280.dp)
                    ) {
                        items(remainingBalls.toList().sorted()) { ballNum ->
                            PoolBall(
                                number = ballNum,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clickable {
                                        val points = if (isAddition) ballNum else -ballNum
                                        players = players!!.mapIndexed { index, player ->
                                            if (index == playerIndex) {
                                                player.copy(score = player.score + points)
                                            } else {
                                                player
                                            }
                                        }
                                        remainingBalls = remainingBalls - ballNum
                                        activeDialog = null
                                    },
                                textSize = 18
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { activeDialog = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}