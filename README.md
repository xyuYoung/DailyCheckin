# RecordYou

原生 Android(Kotlin,无第三方依赖),release 包预计 < 1MB。

## 功能
- 点击日期 = 打卡;再次点击 = 当天第 2 次(数字下显示 x2,继续点击为 x3…)
- 长按日期 = 清除当天打卡
- 右上角云朵 = WebDAV 设置(地址/账号/密码、自动备份开关、立即备份、从云端恢复)
- 每次备份上传完整的新文件:前缀_年_月_日_时分秒.json(如 Phone_2027_01_01_154031.json),不自动删除旧备份;文件内日期按时间降序排列
- Android 12+ 界面与图标使用系统莫奈动态取色(支持深色模式;Android 13+ 支持主题图标)

## 用 GitHub Actions 构建
1. 新建 GitHub 仓库,把本目录所有文件(含 .github)推送上去
2. 打开仓库 Actions → "Build APK" → 运行(推送 main 分支也会自动运行)
3. 构建完成后在 Artifacts 下载 DailyCheckin-apk

### 固定签名(可选,便于覆盖更新)
默认每次构建临时生成签名,不同次构建的 APK 不能互相覆盖安装(需先卸载)。
本地执行:
    keytool -genkeypair -keystore ci.jks -storepass android -keypass android -alias ci -keyalg RSA -keysize 2048 -validity 36500 -dname "CN=DailyCheckin"
    base64 -w0 ci.jks
把输出内容保存为仓库 Secret:KEYSTORE_BASE64 即可。

## WebDAV 地址示例
- 坚果云:https://dav.jianguoyun.com/dav/RecordYou/ (密码用"应用密码")
- 地址填文件夹路径,不存在时会尝试自动创建
