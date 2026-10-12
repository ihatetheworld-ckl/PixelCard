package dev.pixelcard

import android.nfc.NfcAdapter
import android.os.Build
import android.os.Bundle
import android.content.pm.PackageManager
import android.content.ComponentName
import android.app.KeyguardManager
import android.view.WindowManager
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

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
    private var hceWaiting by mutableStateOf(false)
    private var diagnosticKey by mutableStateOf("")
    private var diagnosticBlock by mutableStateOf("1")
    private var diagnosticAuthorized by mutableStateOf(false)
    private var diagnosticKeyB by mutableStateOf(false)
    private var diagnosticResult by mutableStateOf("")
    private var diagnosticWaiting by mutableStateOf(false)
    private val diagnosticLock = Any()
    @Volatile private var diagnosticEpoch = 0L
    private val activeDiagnostic = java.util.concurrent.atomic.AtomicReference<ClassicReadConnection?>(null)
    private var diagnosticTimeout: Job? = null
    private data class PendingRead(val uid: String, val block: Int, val key: ByteArray, val keyB: Boolean, val epoch: Long, val candidates: Boolean = false)
    private var pendingRead: PendingRead? = null
    private var hceTimeout: Job? = null
    private val hceComponent get() = ComponentName(this, TestApduService::class.java)
    private val supportsHce get() = adapter != null && packageManager.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)
    private val store by lazy { VaultStore(this) }
    private val adapter by lazy { NfcAdapter.getDefaultAdapter(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        stopHce()
        lifecycleScope.launch {
            controller = withContext(Dispatchers.IO) { DeviceDiagnostics.controller() }
            try { cards = withContext(Dispatchers.IO) { store.load() } }
            catch (e: Exception) { locked = true; message = "无法解密卡包。保留原文件，清除前不会覆盖。" }
            finally { busy = false }
        }
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF325A46), secondary = Color(0xFF325A46), secondaryContainer = Color(0xFFD5EBDD), surfaceContainer = Color(0xFFE9EDE5), background = Color(0xFFF5F6F1), surface = Color(0xFFF5F6F1))) {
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
                                item { Panel("PixelCard 测试卡", "支持前台测试用 HCE。与你保存的实体卡独立，仅用于自建测试读卡器。")
                                    TextButton(onClick = { navigate("模拟实验室") }) { Text("选择测试卡") } }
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
                                item { Panel("此实体卡尚不能模拟", "目前仅保存元数据。前台 HCE 不能模拟 MIFARE Classic 或发射该卡固定 UID；没有验证校园终端。") }
                                item { TextButton(onClick = { navigate("模拟实验室") }) { Text("查看独立测试卡") } }
                                item { OutlinedButton(onClick = { navigate("授权只读诊断") }) { Text("已知密钥只读诊断") } }
                                item { OutlinedButton(enabled = !busy, onClick = { deleteDialog = true }) { Text("删除这张卡") } }
                            }
                            "授权只读诊断" -> {
                                item { Panel("${selected?.name ?: "未选择卡片"} · 单块读取", "仅使用你有权使用的已知密钥；每次手动开始后只认证一次、读取一个普通数据块。失败不重试，不读取扇区尾块，不修改原卡。密钥及结果不存入卡包，离开页面即清除。读取成功不代表能够模拟校园卡。") }
                                item { OutlinedTextField(value = diagnosticBlock, onValueChange = { diagnosticBlock = it.take(2) }, enabled = !diagnosticWaiting,
                                    label = { Text("数据块编号（1–62，排除尾块）") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()) }
                                item { OutlinedTextField(value = diagnosticKey, onValueChange = { diagnosticKey = it.take(12) }, enabled = !diagnosticWaiting,
                                    label = { Text("12 位十六进制已知密钥") }, visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth()) }
                                item { Row { Switch(checked = diagnosticKeyB, onCheckedChange = { diagnosticKeyB = it }, enabled = !diagnosticWaiting); Text(if (diagnosticKeyB) "使用 Key B" else "使用 Key A", Modifier.padding(12.dp)) } }
                                item { Row { Checkbox(checked = diagnosticAuthorized, onCheckedChange = { diagnosticAuthorized = it }, enabled = !diagnosticWaiting); Text("我持有此卡，并获准对所选范围进行读取或密钥诊断", Modifier.weight(1f)) } }
                                item { Button(onClick = { if (diagnosticWaiting) clearDiagnostic() else armDiagnostic() }, enabled = diagnosticWaiting || (selected != null && diagnosticAuthorized && !busy)) { Text(if (diagnosticWaiting) "取消本次读取" else "开始一次读取，随后贴卡") } }
                                item { Panel("10 个公开候选 · 仅 Key A", "来源：NXP 与 Proxmark3 公开默认值/测试模式。只认证所选块对应的一个扇区，不读取数据，不扫描全部扇区。每项一次；找到匹配、断链、取消或测试约 20 秒即停止。未找到不代表密钥不可恢复。")
                                    OutlinedButton(onClick = { armDiagnostic(candidates = true) }, enabled = !diagnosticWaiting && selected != null && diagnosticAuthorized && !diagnosticKeyB && !busy) { Text("测试 10 个公开候选，随后贴卡") } }
                                if (diagnosticResult.isNotEmpty()) item { Panel("本次诊断", diagnosticResult) }
                            }
                            "模拟实验室" -> {
                                item { Panel(if (supportsHce) "支持测试用 HCE" else "硬件不兼容", "PixelCard 自有测试卡 · ISO-DEP/APDU\n仅完成程序与设备检查，未通过外部读卡器射频测试。不会发射实体校园卡的 UID 或凭证。") }
                                item { Panel(if (hceWaiting) "等待读卡器 · 最长 2 分钟" else "测试卡已停止", "打开本页，点击开始，再贴近你的测试读卡器。离开本页、切到后台或超时即停止；返回后需要再次点击。Google Wallet 保持默认钱包。") }
                                item { Button(onClick = { if (hceWaiting) stopHce() else startHce() }, enabled = hceWaiting || supportsHce) { Text(if (hceWaiting) "停止测试卡" else "开始使用测试卡") } }
                                item { Panel("实体卡限制", "你的 MIFARE Classic 卡当前不能作为门卡使用。公开 HCE 不提供设置实体卡 UID 的接口；特殊权限实验未启用。") }
                                item { Text("状态标准：" + EmulationStatus.entries.joinToString(" · ") { it.label }) }
                                item { Button(onClick = { navigate("设备兼容性检测") }) { Text("查看设备能力") } }
                            }
                            "设备兼容性检测" -> {
                                item { Panel("${Build.MANUFACTURER} ${Build.MODEL}", "Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}\nNFC：${adapter != null} · 开启：$nfcEnabled\nHCE 系统特征：${packageManager.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)}") }
                                item { Panel("控制器证据", "$controller\nAndroid 公开 API 不直接报告 NFC 芯片型号。") }
                                item { Panel(if (supportsHce) "支持测试用 HCE" else "硬件不兼容", "系统特征与测试原型可用；尚未通过外部读卡器射频验证。MIFARE Classic 读取能力和 UID 模拟是不同能力。") }
                            }
                            "设置与隐私" -> {
                                item { Panel("离线 · 无账户", "没有互联网权限，不上传 UID 或凭证。卡包使用 Keystore AES-256-GCM；禁用备份，密钥不导出。") }
                                item { Panel("Google Wallet 共存", "保留默认钱包。测试卡只在模拟实验室前台手动开始，停止或离开后禁用；只使用独立测试协议。读卡页前台会暂时占用 NFC，付款前退出。") }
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
    private fun armDiagnostic(candidates: Boolean = false) {
        var key: ByteArray? = null
        try {
            check(resumed && adapter?.isEnabled == true) { "请先解锁并启用 NFC" }
            val card = selected ?: error("请先选择已保存卡片")
            val block = diagnosticBlock.toIntOrNull() ?: error("数据块编号无效")
            val parsed = if (candidates) ByteArray(6) else ClassicReadPolicy.parseKey(diagnosticKey); key = parsed
            ClassicReadPolicy.validate(block, parsed, diagnosticAuthorized)
            diagnosticEpoch++
            synchronized(diagnosticLock) { pendingRead?.key?.fill(0); pendingRead = PendingRead(card.uid, block, parsed, if (candidates) false else diagnosticKeyB, diagnosticEpoch, candidates) }
            key = null; diagnosticKey = ""; diagnosticWaiting = true; diagnosticResult = "请贴上所选实体卡；等待读取。"; message = ""
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            diagnosticTimeout?.cancel()
            diagnosticTimeout = lifecycleScope.launch { delay(120_000); clearDiagnostic() }
        } catch (e: Exception) { diagnosticKey = ""; message = e.message ?: "无法开始诊断" }
        finally { key?.fill(0) }
    }
    private fun clearDiagnostic() {
        diagnosticEpoch++
        synchronized(diagnosticLock) { pendingRead?.key?.fill(0); pendingRead = null }
        activeDiagnostic.getAndSet(null)?.let { runCatching { it.close() } }
        diagnosticTimeout?.cancel(); diagnosticTimeout = null
        diagnosticKey = ""; diagnosticResult = ""; diagnosticWaiting = false; diagnosticAuthorized = false
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    private fun startHce() {
        if (!resumed || page != "模拟实验室" || !supportsHce || adapter?.isEnabled != true || getSystemService(KeyguardManager::class.java).isDeviceLocked) {
            message = "请先解锁手机、启用系统 NFC，再在模拟实验室开始。"; return
        }
        try {
            TestHceSession.lease.start()
            packageManager.setComponentEnabledSetting(hceComponent, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            hceWaiting = true; message = ""
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            hceTimeout?.cancel()
            hceTimeout = lifecycleScope.launch { delay(120_000); stopHce() }
        } catch (e: Exception) { stopHce(); message = "系统未允许启动测试卡，已停止。" }
    }
    private fun stopHce() {
        TestHceSession.lease.stop(); hceWaiting = false
        hceTimeout?.cancel(); hceTimeout = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        try { packageManager.setComponentEnabledSetting(hceComponent, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP) }
        catch (e: Exception) { message = "测试应答已停止，但系统未确认服务注销；请退出应用后重试。" }
    }
    private fun navigate(next: String) {
        if (next != "模拟实验室") stopHce()
        if (next != "授权只读诊断") { clearDiagnostic(); window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        page = next
        if (next == "授权只读诊断") window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        updateReader()
    }
    override fun onResume() { super.onResume(); resumed = true; nfcEnabled = adapter?.isEnabled == true; if (page == "授权只读诊断") window.addFlags(WindowManager.LayoutParams.FLAG_SECURE); updateReader() }
    override fun onPause() { resumed = false; stopHce(); clearDiagnostic(); updateReader(); super.onPause() }
    private fun updateReader() {
        val nfc = adapter ?: return
        val shouldRead = resumed && page in listOf("添加 NFC 卡", "授权只读诊断") && nfc.isEnabled
        try {
            if (shouldRead && !reading) {
                nfc.enableReaderMode(this, { tag ->
                    val request = synchronized(diagnosticLock) { pendingRead.also { pendingRead = null } }
                    if (request != null) {
                        var connection: ClassicReadConnection? = null
                        try {
                            val result = if (request.candidates) {
                                val outcome = NfcReader.checkPublicCandidates(tag, request.uid, request.block / 4,
                                    isActive = { diagnosticEpoch == request.epoch }, onConnection = { connection = it; activeDiagnostic.set(it) },
                                    progress = { count, total -> runOnUiThread { if (resumed && page == "授权只读诊断" && diagnosticEpoch == request.epoch) diagnosticResult = "已完成 $count/$total 项候选认证 · 扇区 ${request.block / 4} Key A" } })
                                outcome.matchedIndex?.let { "候选 #${it + 1} 通过认证 · 扇区 ${request.block / 4} Key A\n完成 ${outcome.attempts}/10 项，未读取数据。仅此候选和扇区通过认证，不代表模拟成功。" }
                                    ?: "10/10 项已完成，所选扇区 Key A 未匹配。未读取数据；未测试 Key B 或其他扇区，未恢复未知密钥。"
                            } else {
                                val data = NfcReader.readAuthorizedBlock(tag, request.uid, request.block, request.key, request.keyB,
                                    isActive = { diagnosticEpoch == request.epoch }, onConnection = { connection = it; activeDiagnostic.set(it) })
                                "数据块 ${request.block}：${data.hex()}\n一次授权认证读取成功；未写卡，不证明模拟可用。".also { data.fill(0) }
                            }
                            runOnUiThread { if (resumed && page == "授权只读诊断" && diagnosticEpoch == request.epoch) { diagnosticResult = result; diagnosticWaiting = false; diagnosticTimeout?.cancel(); window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) } }
                        } catch (e: Exception) {
                            val failure = when {
                                e is CandidateSessionEnded -> "候选测试取消或超时停止；未完成全部候选，不作无匹配结论。"
                                request.candidates -> "候选测试未完成；可能卡片不匹配、不支持 Classic 1K 或断链。已停止，不能判定全部候选无效。"
                                e is ClassicAuthenticationRejected -> "认证被拒绝；本次密钥未通过该扇区认证。没有重试或读取。"
                                else -> "读取未完成；可能是卡片不匹配、不支持 Classic 1K、断链或访问被拒绝。不能据此判定密钥错误，没有自动重试。"
                            }
                            runOnUiThread { if (resumed && page == "授权只读诊断" && diagnosticEpoch == request.epoch) { diagnosticResult = failure; diagnosticWaiting = false; diagnosticTimeout?.cancel(); window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) } }
                        } finally { request.key.fill(0); connection?.let { activeDiagnostic.compareAndSet(it, null) } }
                        return@enableReaderMode
                    }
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
    Panel(c.type, "UID：${c.uid.ifEmpty { "未提供" }} (${c.uid.length / 2} 字节)\nATQA：${c.atqa ?: "未提供"}（API 字节顺序）\nSAK：${c.sak?.let { "%02X".format(it) } ?: "未提供"}\n扇区：${c.sectors ?: "未知"} · 容量：${c.capacity?.let { "$it 字节" } ?: "未知"}\n技术：${c.technologies.joinToString("\n")}\n\n${c.evidence}\n\n这份卡包记录仅含元数据，没有保存受保护扇区。已知密钥单块诊断结果不写入卡包。")
}
