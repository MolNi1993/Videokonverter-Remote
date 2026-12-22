<p align="center">
  <img src="docs/icon.png" width="112" alt="Videokonverter Remote 应用图标">
</p>

<h1 align="center">Videokonverter Remote</h1>

<p align="center">
  <b>用安卓手机让电脑转换视频，并取回完成的文件</b><br>
  从任意应用分享 · 选择格式、编解码器和质量 · 电脑文件夹中的视频 · 播放并保存结果 · Wi-Fi 和 Tailscale · 11 种语言 · 不使用云端
</p>

<p align="center">
  <a href="LICENSE"><img alt="许可证：Apache-2.0" src="https://img.shields.io/badge/License-Apache--2.0-blue"></a>
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-3DDC84">
  <a href="../../releases/latest"><img alt="版本 1.0" src="https://img.shields.io/badge/Version-1.0-success"></a>
  <img alt="网络：仅连接您自己的电脑" src="https://img.shields.io/badge/Internet-your%20own%20PC%20only-lightgrey">
</p>

<p align="center">
  <a href="README.md">English</a> ·
  <a href="README.fr.md">Français</a> ·
  <a href="README.de.md">Deutsch</a> ·
  <a href="README.ru.md">Русский</a> ·
  <b>中文</b> ·
  <a href="README.hi.md">हिन्दी</a>
</p>

---

本应用是 Windows 11 视频与音频转换器 [Videokonverter](https://github.com/MolNi1993/Videokonverter/blob/main/README.zh.md) 的遥控器。电脑用显卡或处理器完成转换；手机负责发送视频、显示进度并取回结果。没有云端，也不需要账号：手机直接与您的电脑通信。

**下载：** APK 位于[发布页面](../../releases/latest)。需要 Android 10 或更高版本，以及装有 [Videokonverter 8.0 或更高版本](https://github.com/MolNi1993/Videokonverter/releases/latest)的 Windows 11 电脑。

## 截图

| 扫码配对 | 发送视频 | 选择格式 | 电脑上的任务 |
|---|---|---|---|
| ![扫码配对](docs/screenshots/zh/01-pair.png) | ![发送视频](docs/screenshots/zh/02-send.png) | ![选择格式](docs/screenshots/zh/03-format.png) | ![电脑上的任务](docs/screenshots/zh/04-jobs.png) |

| 电脑文件夹中的视频 | 已完成的文件 | 从电脑播放 | 设置 |
|---|---|---|---|
| ![电脑文件夹中的视频](docs/screenshots/zh/05-pc-folders.png) | ![已完成的文件](docs/screenshots/zh/06-results.png) | ![从电脑播放](docs/screenshots/zh/07-player.png) | ![设置](docs/screenshots/zh/08-settings.png) |

<sub>截图中的视频为绘制内容，网络信息均为虚构。</sub>

## 功能

- **发送：** 从图库或任意其他应用分享视频和音频文件，也可在应用内选择。在应用内选择的文件会被直接读取，不在手机上生成临时副本
- **逐个文件设定目标格式：** 使用电脑上的预设，或自行选择文件格式、编解码器、质量或码率、分辨率、帧率、GPU 或 CPU 以及音频
- **电脑上的视频：** 浏览您共享的文件夹（带缩略图），无需移动即可转换单个文件或整个文件夹
- **控制：** 开始、暂停、继续、取消和调整任务顺序，重试或用其他设置重新转换；显示进度和剩余时间，也会在通知中显示
- **外出时：** 中断的传输会从断点继续，双向均可。如果无法连接电脑，应用会等待并稍后发送
- **结果：** 直接从电脑播放完成的文件，保存到 `Movies/Videokonverter` 或 `Music/Videokonverter`，或分享给他人
- **电脑设置：** 目标格式、同时进行的任务数、如何处理已存在的文件，以及全部完成后的操作
- **11 种语言：** 英语、德语、普通话、印地语、西班牙语、法语、阿拉伯语、孟加拉语、葡萄牙语、俄语和乌尔都语，首次启动时选择；浅色和深色主题

## 连接

| 方式 | 适用场景 | 条件 |
|---|---|---|
| Wi-Fi | 手机和电脑在同一网络 | 无 |
| Tailscale | 外出时，无需在路由器上开放端口 | 手机和电脑都安装 [Tailscale](https://tailscale.com)，使用同一账号 |

1. 在电脑的 Videokonverter 左侧打开*远程访问*，勾选*开启远程访问*，然后选择*显示二维码*。
2. 如果 Windows 防火墙阻止访问，请使用同一页面上的按钮。
3. 在应用中点击*扫描二维码*。只需操作一次。

应用会同时检查所有已知地址，优先使用 Wi-Fi，并在网络变化时自动切换。

## 隐私与安全

- 应用只连接已配对的电脑。没有广告、没有分析、没有第三方服务。
- 连接经过加密（TLS）。应用只接受指纹与二维码中一致的证书。
- 二维码中的一次性代码五分钟内有效，且只能配对一次。每部手机都有自己的访问密钥，可随时在电脑上移除。
- 电脑只向手机显示您在电脑上共享的文件夹。原文件绝不会被更改或删除。
- 从列表中移除任务时，电脑会删除收到的视频，最迟在转换后一天或 Videokonverter 下次启动时删除。转换后的文件会保留。
- 解除配对不会影响已保存在手机上的文件。
- 相机只用于扫描二维码；也可以粘贴代码。

接口的技术细节（英文）：Videokonverter 仓库中的 [Remote access](https://github.com/MolNi1993/Videokonverter/blob/main/docs/REMOTE-ACCESS.md)。

## 从源代码构建

需要 JDK 17 或更高版本以及 Android SDK（平台 37）。

```
./gradlew :app:assembleGithubRelease
./gradlew :app:testGithubDebugUnitTest
```

没有 `signing/signing.properties` 文件时，APK 不会签名。`tests/` 中的脚本会在设备或模拟器上操作完成的 APK，并与真实程序配合测试，需要 Node.js 22 或更高版本；`languages_test.js` 会依次检查全部 11 种语言，并生成上面的截图。

## 项目结构

```
app/src/main/java/app/videokonverterremote/
  data/      已配对的电脑、状态、已保存的设置
  net/       加密连接、线路选择、文件传输
  service/   传输和转换期间的通知
  ui/        界面（Jetpack Compose）
app/src/main/res/values*/   11 种语言的文本
app/src/test/               单元测试
tests/                      测试完成的 APK 和已安装的 Windows 程序
```

## 许可证

[Apache License 2.0](LICENSE)。所用的库列在 [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md) 中。Windows 程序 [Videokonverter](https://github.com/MolNi1993/Videokonverter/blob/main/README.zh.md) 是采用 GPL-3.0-or-later 许可证的独立项目。

## 已知限制

- 电脑必须开机且未睡眠，并运行 Videokonverter（可以留在通知区域）。应用无法唤醒电脑。
- 手机或电脑上的其他 VPN 可能会阻断连接。Android 同一时间只允许一个 VPN。
- 应用本身不进行转换。能否直接播放完成的文件取决于手机支持的编解码器；下载始终可用。
- *完成*页面只显示开启远程访问期间转换的文件。
