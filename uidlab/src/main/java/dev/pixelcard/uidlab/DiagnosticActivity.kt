package dev.pixelcard.uidlab

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.concurrent.Executors

class DiagnosticActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 60, 40, 40) }
        val introduction = TextView(this).apply { textSize = 16f; text = "PixelCard UID 只读诊断\n\n独立实验包；没有 UID 发射或 NFC 配置修改功能。权限仅临时用于读取接口诊断；结果不上传。不能作为校园卡使用。" }
        val button = Button(this).apply { text = "运行只读诊断" }
        column.addView(introduction); column.addView(button)
        val report = TextView(this).apply { textSize = 14f }; column.addView(report)
        button.setOnClickListener {
            button.isEnabled = false
            executor.execute {
                val result = try { ReadOnlyProbe.run(this).toString(2) } catch (e: Exception) { "诊断失败：${e.javaClass.simpleName}" }
                runOnUiThread { if (!isDestroyed) { report.text = result; button.isEnabled = true } }
            }
        }
        setContentView(ScrollView(this).apply { addView(column) })
    }
    override fun onDestroy() { executor.shutdown(); super.onDestroy() }
}
