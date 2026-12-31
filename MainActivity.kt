
package com.qualitystudio.app

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

private data class Game(
    val name: String,
    val packageName: String = ""
)

private data class Profile(
    val id: Long,
    val gameName: String,
    val name: String,
    val quality: String = "均衡",
    val fps: Int = 60,
    val resolution: String = "设备默认"
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QualityStudioApp()
        }
    }
}

@Composable
private fun QualityStudioApp() {
    val context = LocalContext.current

    var page by remember { mutableStateOf("首页") }
    var games by remember { mutableStateOf(loadGames(context)) }
    var profiles by remember { mutableStateOf(loadProfiles(context)) }
    var selectedGame by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<Long?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            exportData(context, uri, games, profiles)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val imported = importData(context, uri)
            if (imported != null) {
                games = imported.first
                profiles = imported.second
                saveGames(context, games)
                saveProfiles(context, profiles)
            }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = androidx.compose.ui.graphics.Color(0xFF8AB4F8),
            secondary = androidx.compose.ui.graphics.Color(0xFF80CBC4),
            background = androidx.compose.ui.graphics.Color(0xFF101318),
            surface = androidx.compose.ui.graphics.Color(0xFF1A2028)
        )
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar {
                    listOf(
                        Triple("首页", Icons.Default.Home, "首页"),
                        Triple("游戏", Icons.Default.SportsEsports, "游戏管理"),
                        Triple("配置", Icons.Default.Tune, "配置管理"),
                        Triple("设置", Icons.Default.Settings, "设置")
                    ).forEach { (label, icon, target) ->
                        NavigationBarItem(
                            selected = page == target,
                            onClick = { page = target },
                            icon = {
                                Icon(icon, contentDescription = label)
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 18.dp)
            ) {
                Spacer(Modifier.height(18.dp))

                when (page) {
                    "首页" -> HomePage(
                        gameCount = games.size,
                        profileCount = profiles.size,
                        onGames = { page = "游戏管理" },
                        onProfiles = { page = "配置管理" }
                    )

                    "游戏管理" -> GamesPage(
                        games = games,
                        profiles = profiles,
                        onAdd = { name, pkg ->
                            if (games.none { it.name.equals(name.trim(), true) }) {
                                games = games + Game(name.trim(), pkg.trim())
                                saveGames(context, games)
                            }
                        },
                        onDelete = { index ->
                            val removed = games[index]
                            games = games.toMutableList().also {
                                it.removeAt(index)
                            }
                            profiles = profiles.filterNot {
                                it.gameName == removed.name
                            }
                            saveGames(context, games)
                            saveProfiles(context, profiles)
                        },
                        onOpenProfiles = { game ->
                            selectedGame = game
                            page = "配置管理"
                        }
                    )

                    "配置管理" -> ProfilesPage(
                        games = games,
                        profiles = profiles,
                        selectedGame = selectedGame,
                        onSelectGame = { selectedGame = it },
                        onAdd = {
                            if (selectedGame.isNotBlank()) {
                                val nextId =
                                    (profiles.maxOfOrNull { it.id } ?: 0L) + 1L

                                profiles = profiles + Profile(
                                    nextId,
                                    selectedGame,
                                    "配置 ${profiles.count {
                                        it.gameName == selectedGame
                                    } + 1}"
                                )

                                saveProfiles(context, profiles)
                                editingId = nextId
                                page = "配置编辑"
                            }
                        },
                        onEdit = { profile ->
                            editingId = profile.id
                            page = "配置编辑"
                        },
                        onDelete = { id ->
                            profiles = profiles.filterNot { it.id == id }
                            saveProfiles(context, profiles)
                        },
                        onExport = {
                            exportLauncher.launch("quality-studio-backup.json")
                        },
                        onImport = {
                            importLauncher.launch(
                                arrayOf("application/json", "text/*")
                            )
                        }
                    )

                    "配置编辑" -> {
                        val current = profiles.firstOrNull {
                            it.id == editingId
                        }

                        if (current == null) {
                            page = "配置管理"
                        } else {
                            ProfileEditor(
                                current,
                                onSave = { updated ->
                                    profiles = profiles.map {
                                        if (it.id == updated.id) updated else it
                                    }
                                    saveProfiles(context, profiles)
                                    page = "配置管理"
                                },
                                onCancel = {
                                    page = "配置管理"
                                }
                            )
                        }
                    }

                    else -> SettingsPage(
                        onExport = {
                            exportLauncher.launch("quality-studio-backup.json")
                        },
                        onImport = {
                            importLauncher.launch(
                                arrayOf("application/json", "text/*")
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Heading(title: String, subtitle: String? = null) {
    Text(
        title,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold
    )

    if (subtitle != null) {
        Spacer(Modifier.height(5.dp))
        Text(
            subtitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Spacer(Modifier.height(18.dp))
}

@Composable
private fun HomePage(
    gameCount: Int,
    profileCount: Int,
    onGames: () -> Unit,
    onProfiles: () -> Unit
) {
    Heading("画质工坊", "多款游戏通用 · 免费 · 离线优先")

    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text(
                "本地游戏配置中心",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "游戏：$gameCount    配置：$profileCount",
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "每款游戏可分别管理配置。配置保存于本机，不会自动修改游戏文件。",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Spacer(Modifier.height(18.dp))

    ActionTile(
        "游戏管理",
        "添加、查看和管理多款游戏",
        Icons.Default.SportsEsports,
        onGames
    )

    ActionTile(
        "配置管理",
        "按游戏创建和编辑画质配置",
        Icons.Default.Tune,
        onProfiles
    )
}

@Composable
private fun ActionTile(
    title: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Card(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )

            Spacer(Modifier.width(14.dp))

            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(Icons.Default.ChevronRight, null)
        }
    }
}

@Composable
private fun GamesPage(
    games: List<Game>,
    profiles: List<Profile>,
    onAdd: (String, String) -> Unit,
    onDelete: (Int) -> Unit,
    onOpenProfiles: (String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var pkg by remember { mutableStateOf("") }

    Heading(
        "游戏管理",
        "手动添加游戏；不扫描设备，也不需要联网"
    )

    Button(
        onClick = {
            name = ""
            pkg = ""
            showDialog = true
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Default.Add, null)
        Spacer(Modifier.width(8.dp))
        Text("添加游戏")
    }

    Spacer(Modifier.height(12.dp))

    if (games.isEmpty()) {
        Text(
            "还没有游戏。点击“添加游戏”创建第一项。",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        LazyColumn {
            itemsIndexed(games) { index, game ->
                Card(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.SportsEsports,
                            null,
                            tint = MaterialTheme.colorScheme.primary
                        )

                        Spacer(Modifier.width(12.dp))

                        Column(
                            Modifier
                                .weight(1f)
                                .clickable {
                                    onOpenProfiles(game.name)
                                }
                        ) {
                            Text(
                                game.name,
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                (if (game.packageName.isBlank()) {
                                    "未填写包名"
                                } else {
                                    game.packageName
                                }) + " · ${profiles.count {
                                    it.gameName == game.name
                                }} 个配置",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = {
                                onOpenProfiles(game.name)
                            }
                        ) {
                            Icon(Icons.Default.Tune, "配置")
                        }

                        IconButton(
                            onClick = {
                                onDelete(index)
                            }
                        ) {
                            Icon(Icons.Default.Delete, "删除")
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = {
                showDialog = false
            },
            title = {
                Text("添加游戏")
            },
            text = {
                Column {
                    OutlinedTextField(
                        name,
                        { name = it },
                        label = { Text("游戏名称（必填）") },
                        singleLine = true
                    )

                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        pkg,
                        { pkg = it },
                        label = { Text("游戏包名（选填）") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAdd(name, pkg)
                            showDialog = false
                        }
                    }
                ) {
                    Text("添加")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDialog = false
                    }
                ) {
                    Text("取消")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfilesPage(
    games: List<Game>,
    profiles: List<Profile>,
    selectedGame: String,
    onSelectGame: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Profile) -> Unit,
    onDelete: (Long) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    Heading("配置管理", "每款游戏拥有独立配置")

    if (games.isEmpty()) {
        Text("请先到“游戏管理”添加游戏。")
        return
    }

    var expanded by remember { mutableStateOf(false) }

    val currentGame = selectedGame.takeIf { s ->
        games.any { it.name == s }
    } ?: games.first().name

    LaunchedEffect(currentGame) {
        if (selectedGame != currentGame) {
            onSelectGame(currentGame)
        }
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = {
            expanded = !expanded
        }
    ) {
        OutlinedTextField(
            value = currentGame,
            onValueChange = {},
            readOnly = true,
            label = { Text("选择游戏") },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded)
            },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
            }
        ) {
            games.forEach { game ->
                DropdownMenuItem(
                    text = { Text(game.name) },
                    onClick = {
                        onSelectGame(game.name)
                        expanded = false
                    }
                )
            }
        }
    }

    Spacer(Modifier.height(12.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onAdd,
            modifier = Modifier.weight(1f)
        ) {
            Text("新建配置")
        }

        OutlinedButton(onClick = onExport) {
            Text("导出")
        }

        OutlinedButton(onClick = onImport) {
            Text("导入")
        }
    }

    Spacer(Modifier.height(12.dp))

    val visible = profiles.filter {
        it.gameName == currentGame
    }

    if (visible.isEmpty()) {
        Text(
            "该游戏还没有配置，点击“新建配置”。",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        LazyColumn {
            itemsIndexed(visible) { _, profile ->
                Card(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                profile.name,
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                "${profile.quality} · ${profile.fps} FPS · ${profile.resolution}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(
                            onClick = {
                                onEdit(profile)
                            }
                        ) {
                            Icon(Icons.Default.Edit, "编辑")
                        }

                        IconButton(
                            onClick = {
                                onDelete(profile.id)
                            }
                        ) {
                            Icon(Icons.Default.Delete, "删除")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileEditor(
    profile: Profile,
    onSave: (Profile) -> Unit,
    onCancel: () -> Unit
) {
    var name by remember(profile.id) {
        mutableStateOf(profile.name)
    }

    var quality by remember(profile.id) {
        mutableStateOf(profile.quality)
    }

    var fps by remember(profile.id) {
        mutableIntStateOf(profile.fps)
    }

    var resolution by remember(profile.id) {
        mutableStateOf(profile.resolution)
    }

    Heading("配置编辑", profile.gameName)

    OutlinedTextField(
        name,
        { name = it },
        label = { Text("配置名称") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )

    Spacer(Modifier.height(14.dp))

    Text("画质档位", fontWeight = FontWeight.SemiBold)

    Column {
        listOf(
            "流畅",
            "均衡",
            "高清",
            "HDR（需游戏支持）",
            "超高清（需游戏支持）"
        ).forEach { option ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = quality == option,
                    onClick = { quality = option }
                )
                Text(option)
            }
        }
    }

    Spacer(Modifier.height(8.dp))

    Text("目标帧率", fontWeight = FontWeight.SemiBold)

    Column {
        listOf(30, 40, 60, 90, 120).forEach { value ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = fps == value,
                    onClick = { fps = value }
                )
                Text("$value FPS")
            }
        }
    }

    Spacer(Modifier.height(8.dp))

    Text("分辨率预设", fontWeight = FontWeight.SemiBold)

    Column {
        listOf("设备默认", "低", "中", "高").forEach { value ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = resolution == value,
                    onClick = { resolution = value }
                )
                Text(value)
            }
        }
    }

    Spacer(Modifier.height(8.dp))

    Text(
        "这些选项目前只保存为配置数据，是否能应用由具体游戏和设备权限决定。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(Modifier.height(12.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.weight(1f)
        ) {
            Text("取消")
        }

        Button(
            onClick = {
                onSave(
                    profile.copy(
                        name = name.ifBlank { "未命名配置" },
                        quality = quality,
                        fps = fps,
                        resolution = resolution
                    )
                )
            },
            modifier = Modifier.weight(1f)
        ) {
            Text("保存")
        }
    }
}

@Composable
private fun SettingsPage(
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    Heading("设置", "隐私优先 · 本地数据")

    ActionTile(
        "导出全部数据",
        "将游戏列表和配置保存为 JSON 文件",
        Icons.Default.FileUpload,
        onExport
    )

    ActionTile(
        "导入数据",
        "从之前导出的 JSON 文件恢复",
        Icons.Default.FileDownload,
        onImport
    )

    Text(
        "本版本不申请 INTERNET 权限，不包含登录、会员、卡密、广告或服务器授权。",
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private fun saveGames(
    context: Context,
    games: List<Game>
) {
    val arr = JSONArray()

    games.forEach { g ->
        arr.put(
            JSONObject()
                .put("name", g.name)
                .put("packageName", g.packageName)
        )
    }

    context.getSharedPreferences("quality_studio", 0)
        .edit()
        .putString("games", arr.toString())
        .apply()
}

private fun loadGames(context: Context): List<Game> = try {
    val raw = context.getSharedPreferences("quality_studio", 0)
        .getString("games", "[]") ?: "[]"

    val arr = JSONArray(raw)

    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        Game(o.optString("name"), o.optString("packageName"))
    }
} catch (_: Exception) {
    emptyList()
}

private fun saveProfiles(
    context: Context,
    profiles: List<Profile>
) {
    val arr = JSONArray()

    profiles.forEach { p ->
        arr.put(
            JSONObject().apply {
                put("id", p.id)
                put("gameName", p.gameName)
                put("name", p.name)
                put("quality", p.quality)
                put("fps", p.fps)
                put("resolution", p.resolution)
            }
        )
    }

    context.getSharedPreferences("quality_studio", 0)
        .edit()
        .putString("profiles", arr.toString())
        .apply()
}

private fun loadProfiles(context: Context): List<Profile> = try {
    val raw = context.getSharedPreferences("quality_studio", 0)
        .getString("profiles", "[]") ?: "[]"

    val arr = JSONArray(raw)

    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)

        Profile(
            o.optLong("id", i.toLong() + 1),
            o.optString("gameName"),
            o.optString("name", "配置"),
            o.optString("quality", "均衡"),
            o.optInt("fps", 60),
            o.optString("resolution", "设备默认")
        )
    }
} catch (_: Exception) {
    emptyList()
}

private fun exportData(
    context: Context,
    uri: Uri,
    games: List<Game>,
    profiles: List<Profile>
) {
    val root = JSONObject()
    val gameArray = JSONArray()

    games.forEach { game ->
        val gameObject = JSONObject()
        gameObject.put("name", game.name)
        gameObject.put("packageName", game.packageName)
        gameArray.put(gameObject)
    }

    val profileArray = JSONArray()

    profiles.forEach { p ->
        val profileObject = JSONObject()
        profileObject.put("id", p.id)
        profileObject.put("gameName", p.gameName)
        profileObject.put("name", p.name)
        profileObject.put("quality", p.quality)
        profileObject.put("fps", p.fps)
        profileObject.put("resolution", p.resolution)
        profileArray.put(profileObject)
    }

    root.put("formatVersion", 1)
    root.put("games", gameArray)
    root.put("profiles", profileArray)

    context.contentResolver
        .openOutputStream(uri)
        ?.bufferedWriter(Charsets.UTF_8)
        ?.use {
            it.write(root.toString(2))
        }
}

private fun importData(
    context: Context,
    uri: Uri
): Pair<List<Game>, List<Profile>>? {
    return try {
        val raw = context.contentResolver
            .openInputStream(uri)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: return null

        val root = JSONObject(raw)
        val gameArray = root.getJSONArray("games")
        val profileArray = root.getJSONArray("profiles")

        val games = (0 until gameArray.length()).map { i ->
            val o = gameArray.getJSONObject(i)
            Game(
                o.getString("name"),
                o.optString("packageName")
            )
        }

        val profiles = (0 until profileArray.length()).map { i ->
            val o = profileArray.getJSONObject(i)

            Profile(
                o.optLong("id", i.toLong() + 1),
                o.getString("gameName"),
                o.optString("name", "配置"),
                o.optString("quality", "均衡"),
                o.optInt("fps", 60),
                o.optString("resolution", "设备默认")
            )
        }

        games to profiles
    } catch (_: Exception) {
        null
    }
}
