package dev.pixelcard

import android.nfc.NfcAdapter
import android.os.Build
import android.os.Bundle
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var page by mutableStateOf("我的卡包")
    private var cards by mutableStateOf<List<CardRecord>>(emptyList())
    private var draft by mutableStateOf<CardRecord?>(null)
    private var selected by mutableStateOf<CardRecord?>(null)
    private var message by mutableStateOf("")
    private var busy by mutableStateOf(true)
    private var locked by mutableStateOf(false)
    private var nfcEnabled by mutableStateOf(false)
    private var controller by mutableStateOf("检测中")
    private var resumed = false
    private var reading by mutableStateOf(false)
    private var clearDialog by mutableStateOf(false)
    private var deleteDialog by mutableStateOf(false)
    private val store by lazy { VaultStore(this) }
    private val adapter by lazy { NfcAdapter.getDefaultAdapter(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            controller = withContext(Dispatchers.IO) { DeviceDiagnostics.controller() }
            try { cards = withContext(Dispatchers.IO) { store.load() } }
            catch (e: Exception) { locked = true; message = "无法解密卡包。保留原文件，清除前不会覆盖。" }
            finally { busy = false }
        }
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF325A46), background = Color(0xFFF5F6F1), surface = Color(0xFFF5F6F1))) {
                BackHandler(page != "我的卡包") { navigate("我的卡包") }
                Scaffold(bottomBar = {
                    NavigationBar {
                        listOf("我的卡包", "模拟实验室", "设置与隐私").forEach { p ->
                            NavigationBarItem(selected = page == p, onClick = { navigate(p) },
                                icon = { Text(when(p) { "我的卡包" -> "▣"; "模拟实验室" -> "◈"; else -> "⚙" }) }, label = { Text(p) })
                        }
                    }
                }) { padding ->
                    LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        item { Spacer(Modifier.height(12.dp)); Text("PIXELCARD", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(8.dp)); Text(page, style = MaterialTheme.typography.headlineLarge) }
                        if (message.isNotEmpty()) item { Text(message, color = MaterialTheme.colorScheme.error) }
                        when (page) {
                            "我的卡包" -> {
                                item { Text("私密保存在这台设备上", style = MaterialTheme.typography.bodyLarge)
                                    Spacer(Modifier.height(16.dp)); Button(onClick = { draft = null; navigate("添加 NFC 卡") }, enabled = !busy && !locked) { Text("＋ 添加 NFC 卡") } }
                                if (cards.isEmpty()) item { Panel("你的卡包，从一张卡开始", "扫描并保存卡片信息。保存元数据不代表复制凭证或具备模拟能力。") }
                                items(cards, key = { it.id }) { c -> CardCover(c) { selected = c; navigate("卡片详情") } }
                            }
                            "添加 NFC 卡" -> {
                                item { Panel("${if (reading) "等待读卡" else "读卡尚未启动"}", when {
                                    adapter == null -> "设备没有 NFC。"
                                    !nfcEnabled -> "系统 NFC 已关闭。请自行在系统设置中启用，再返回本页。"
                                    else -> "将卡片贴近手机背部。读卡模式仅在本页前台生效，会暂时占用 NFC；付款前离开此页。"
                                }) }
                                draft?.let { c ->
                                    item { Metadata(c) }
                                    item { OutlinedTextField(value = c.name, onValueChange = { draft = c.copy(name = it.take(80)) }, label = { Text("卡片名称") }, modifier = Modifier.fillMaxWidth()) }
                                    item { Button(enabled = !busy && !locked && c.name.isNotBlank(), onClick = {
                                        val current = draft ?: return@Button
                                        persist(cards + current.copy(name = current.name.trim())) { draft = null; navigate("我的卡包") }
                                    }) { Text("保存到本地卡包") } }
                                }
                            }
                            "卡片详情" -> selected?.let { c ->
                                item { CardCover(c) {} }
                                item { Metadata(c) }
                                item { Panel("模拟状态：未检测", "本阶段只读元数据。不会把卡包中保存的 UID 发射出去，也未验证任何校园终端。") }
                                item { OutlinedButton(enabled = !busy, onClick = { deleteDialog = true }) { Text("删除这张卡") } }
                            }
                            "模拟实验室" -> {
                                item { Panel("未检测", "第一阶段没有模拟服务。UID、ISO-DEP/APDU、MIFARE Classic 与安全元件凭证是不同能力。") }
                                item { Panel("实验边界", "后续仅为自建读卡器实现测试 HCE。公开 HCE 不提供设置实体卡 UID 的接口；特殊权限研究尚未启用。") }
                                item { Text("状态标准：" + EmulationStatus.entries.joinToString(" · ") { it.label }) }
                                item { Button(onClick = { navigate("设备兼容性检测") }) { Text("查看设备能力") } }
                            }
                            "设备兼容性检测" -> {
                                item { Panel("${Build.MANUFACTURER} ${Build.MODEL}", "Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}\nNFC：${adapter != null} · 开启：$nfcEnabled\nHCE 系统特征：${packageManager.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)}") }
                                item { Panel("控制器证据", "$controller\nAndroid 公开 API 不直接报告 NFC 芯片型号。") }
                                item { Panel("模拟状态：未检测", "系统声明 HCE 特征不等于本项目测试通过。MifareClassic 读取能力要看实卡技术列表；UID 模拟未获证实。") }
                            }
                            "设置与隐私" -> {
                                item { Panel("离线 · 无账户", "没有互联网权限，不上传 UID 或凭证。卡包使用 Keystore AES-256-GCM；禁用备份，密钥不导出。") }
                                item { Panel("Google Wallet 共存", "不请求默认钱包，不注册支付 AID，不修改系统设置。读卡页前台会临时占用 NFC，退出页面或切到后台自动释放。") }
                                item { Button(onClick = { navigate("设备兼容性检测") }) { Text("设备兼容性检测") } }
                                item { OutlinedButton(enabled = !busy, onClick = { clearDialog = true }) { Text("清除全部本地数据") } }
                            }
                        }
                        item { Text("独立应用 · 不隶属于 Google Wallet", style = MaterialTheme.typography.labelSmall); Spacer(Modifier.height(16.dp)) }
                    }
                }
                if (clearDialog) AlertDialog(onDismissRequest = { clearDialog = false }, title = { Text("清除本地卡包？") },
                    text = { Text("删除全部卡片元数据和加密密钥，无法撤销。不会修改实体卡或系统钱包。") },
                    confirmButton = { TextButton(onClick = {
                        clearDialog = false; busy = true
                        lifecycleScope.launch {
                            try { withContext(Dispatchers.IO) { store.clear() }; cards = emptyList(); draft = null; selected = null; locked = false; message = ""; navigate("我的卡包") }
                            catch (e: Exception) { message = "清除失败，请重试。" }
                            finally { busy = false }
                        }
                    }) { Text("清除") } }, dismissButton = { TextButton(onClick = { clearDialog = false }) { Text("取消") } })
                if (deleteDialog) AlertDialog(onDismissRequest = { deleteDialog = false }, title = { Text("删除这张卡？") },
                    confirmButton = { TextButton(onClick = { deleteDialog = false; persist(cards.filterNot { it.id == selected?.id }) { selected = null; navigate("我的卡包") } }) { Text("删除") } },
                    dismissButton = { TextButton(onClick = { deleteDialog = false }) { Text("取消") } })
            }
        }
    }
    private fun persist(next: List<CardRecord>, done: () -> Unit) {
        if (busy || locked) return
        busy = true
        lifecycleScope.launch {
            try { withContext(Dispatchers.IO) { store.save(next) }; cards = next; message = ""; done() }
            catch (e: Exception) { message = "保存失败，已有卡包未被覆盖。" }
            finally { busy = false }
        }
    }
    private fun navigate(next: String) { page = next; updateReader() }
    override fun onResume() { super.onResume(); resumed = true; nfcEnabled = adapter?.isEnabled == true; updateReader() }
    override fun onPause() { resumed = false; updateReader(); super.onPause() }
    private fun updateReader() {
        val nfc = adapter ?: return
        val shouldRead = resumed && page == "添加 NFC 卡" && nfc.isEnabled
        try {
            if (shouldRead && !reading) {
                nfc.enableReaderMode(this, { tag ->
                    try {
                        val record = NfcReader.inspect(tag)
                        runOnUiThread { if (resumed && page == "添加 NFC 卡") { draft = record; message = "" } }
                    } catch (e: Exception) { runOnUiThread { message = "无法获取元数据，请移开卡片后重试。" } }
                }, NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_NFC_F or
                    NfcAdapter.FLAG_READER_NFC_V or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK, null)
                reading = true
            } else if (!shouldRead && reading) { nfc.disableReaderMode(this); reading = false }
        } catch (e: Exception) { reading = false; message = "系统无法启动读卡，请检查 NFC 状态。" }
    }
}

@Composable private fun Panel(title: String, body: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFE9EDE5))) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium); Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
@Composable private fun CardCover(c: CardRecord, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF264D3E), Color(0xFF56765D)))).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("PIXELCARD  /  本地卡片", color = Color(0xFFD5EBDD), style = MaterialTheme.typography.labelMedium)
            Text(c.name, color = Color.White, style = MaterialTheme.typography.headlineSmall)
            Text(c.type, color = Color.White); Text("已保存元数据 · 模拟未检测", color = Color(0xFFD5EBDD), style = MaterialTheme.typography.labelMedium)
        }
    }
}
@Composable private fun Metadata(c: CardRecord) {
    Panel(c.type, "UID：${c.uid.ifEmpty { "未提供" }} (${c.uid.length / 2} 字节)\nATQA：${c.atqa ?: "未提供"}（API 字节顺序）\nSAK：${c.sak?.let { "%02X".format(it) } ?: "未提供"}\n扇区：${c.sectors ?: "未知"} · 容量：${c.capacity?.let { "$it 字节" } ?: "未知"}\n技术：${c.technologies.joinToString("\n")}\n\n${c.evidence}\n\n只读诊断：本阶段仅元数据；未认证、未读取受保护扇区。")
}
