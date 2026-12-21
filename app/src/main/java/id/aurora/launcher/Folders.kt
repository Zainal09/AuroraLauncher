package id.aurora.launcher

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.aurora.launcher.logic.Folder

/** Isi satu sel di grid home: aplikasi atau folder. */
sealed interface HomeTile {
    data class App(val app: AppItem) : HomeTile
    data class Dir(val folder: Folder, val apps: List<AppItem>) : HomeTile
}

/** Aksi yang tersedia dari menu tekan-tahan di home. */
class HomeActions(
    val folders: List<Folder>,
    val move: (token: String, delta: Int) -> Unit,
    val newFolder: (pkg: String) -> Unit,
    val toFolder: (pkg: String, folderId: String) -> Unit,
    val openFolder: (folderId: String) -> Unit,
) {
    fun appMenu(pkg: String): List<Pair<String, () -> Unit>> = buildList {
        add("Geser ke depan" to { move(pkg, -1) })
        add("Geser ke belakang" to { move(pkg, 1) })
        add("Buat folder" to { newFolder(pkg) })
        folders.forEach { f -> add("Masukkan ke ${f.name}" to { toFolder(pkg, f.id) }) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderIcon(
    tile: HomeTile.Dir,
    p: Palette,
    size: Dp,
    showLabel: Boolean,
    labelWidth: Dp,
    tint: ColorFilter?,
    actions: HomeActions,
) {
    var menu by remember { mutableStateOf(false) }
    val token = "@" + tile.folder.id
    Box {
        Column(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(onClick = { actions.openFolder(tile.folder.id) }, onLongClick = { menu = true })
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val mini = size * 0.38f
            Column(
                Modifier
                    .size(size)
                    .clip(RoundedCornerShape(size * 0.23f))
                    .background(p.glass)
                    .border(1.dp, p.border, RoundedCornerShape(size * 0.23f))
                    .padding(size * 0.08f),
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                tile.apps.take(4).chunked(2).forEach { r ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        r.forEach { a ->
                            Image(
                                bitmap = a.icon,
                                contentDescription = a.label,
                                colorFilter = tint,
                                modifier = Modifier.size(mini).clip(RoundedCornerShape(mini * 0.23f)),
                            )
                        }
                    }
                }
            }
            if (showLabel) {
                Text(
                    tile.folder.name,
                    color = p.text,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp).width(labelWidth),
                )
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Buka folder") }, onClick = {
                menu = false
                actions.openFolder(tile.folder.id)
            })
            DropdownMenuItem(text = { Text("Geser ke depan") }, onClick = {
                menu = false
                actions.move(token, -1)
            })
            DropdownMenuItem(text = { Text("Geser ke belakang") }, onClick = {
                menu = false
                actions.move(token, 1)
            })
        }
    }
}

@Composable
fun FolderOverlay(
    folder: Folder,
    apps: List<AppItem>,
    p: Palette,
    tint: ColorFilter?,
    onRename: (String) -> Unit,
    onRemove: (AppItem) -> Unit,
    onOpen: (AppItem) -> Unit,
    onClose: () -> Unit,
) {
    var text by remember(folder.id) { mutableStateOf(folder.name) }
    Scrim(p, onClose) {
        Column(
            Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(p.panel)
                .border(1.dp, p.border, RoundedCornerShape(28.dp))
                .consumeTaps()
                .padding(vertical = 16.dp),
        ) {
            BasicTextField(
                value = text,
                onValueChange = {
                    text = it
                    onRename(it)
                },
                singleLine = true,
                textStyle = TextStyle(color = p.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                cursorBrush = SolidColor(p.accent),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            )
            Text(
                "Ketuk nama untuk mengganti",
                color = p.subtext,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            LazyColumn(Modifier.weight(1f, fill = false).padding(top = 8.dp)) {
                items(apps.size, key = { apps[it].pkg }) { i ->
                    val a = apps[i]
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(a) }.padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            bitmap = a.icon,
                            contentDescription = a.label,
                            colorFilter = tint,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                        )
                        Text(a.label, color = p.text, fontSize = 16.sp, modifier = Modifier.padding(start = 14.dp).weight(1f))
                        Text(
                            "Keluarkan",
                            color = p.accent,
                            fontSize = 14.sp,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onRemove(a) }.padding(8.dp),
                        )
                    }
                }
            }
        }
    }
}
