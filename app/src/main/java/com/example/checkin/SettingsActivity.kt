package com.example.checkin

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Switch
import android.widget.Toast

class SettingsActivity : Activity() {
    private lateinit var etUrl: EditText
    private lateinit var etUser: EditText
    private lateinit var etPass: EditText
    private lateinit var etPrefix: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        setContentView(R.layout.activity_settings)

        etUrl = findViewById(R.id.etUrl)
        etUser = findViewById(R.id.etUser)
        etPass = findViewById(R.id.etPass)
        etPrefix = findViewById(R.id.etPrefix)
        etUrl.setText(Store.url)
        etUser.setText(Store.user)
        etPass.setText(Store.pass)
        etPrefix.setText(Store.prefix)

        val sw = findViewById<Switch>(R.id.swAuto)
        sw.isChecked = Store.autoBackup
        sw.setOnCheckedChangeListener { _, checked -> Store.autoBackup = checked }

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<Button>(R.id.btnBackup).setOnClickListener {
            saveFields()
            if (!WebDav.configured()) { toast("请先填写服务器地址"); return@setOnClickListener }
            toast("备份中…")
            WebDav.upload { err -> toast(if (err == null) "已同步WebDav" else "备份失败:$err") }
        }

        findViewById<Button>(R.id.btnRestore).setOnClickListener {
            saveFields()
            if (!WebDav.configured()) { toast("请先填写服务器地址"); return@setOnClickListener }
            WebDav.list { names, err ->
                when {
                    err != null -> toast("获取备份列表失败:$err")
                    names.isNullOrEmpty() -> toast("云端没有备份文件")
                    else -> chooseBackup(names)
                }
            }
        }
    }

    private fun chooseBackup(names: List<String>) {
        AlertDialog.Builder(this)
            .setTitle("选择要恢复的备份")
            .setItems(names.toTypedArray()) { _, which -> confirmRestore(names[which]) }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun confirmRestore(name: String) {
        AlertDialog.Builder(this)
            .setMessage("将用 $name 覆盖本地所有打卡记录,确定吗?")
            .setNegativeButton("取消", null)
            .setPositiveButton("恢复") { _, _ ->
                WebDav.download(name) { text, err ->
                    when {
                        err != null -> toast("恢复失败:$err")
                        text != null && Store.importJson(text) -> toast("恢复成功")
                        else -> toast("备份文件格式不正确")
                    }
                }
            }
            .show()
    }

    private fun saveFields() {
        Store.url = etUrl.text.toString().trim()
        Store.user = etUser.text.toString().trim()
        Store.pass = etPass.text.toString()
        Store.prefix = etPrefix.text.toString().trim()
    }

    override fun onPause() {
        super.onPause()
        saveFields()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
