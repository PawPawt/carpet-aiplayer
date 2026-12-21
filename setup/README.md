# 本地推理和中文朗读

**适用于 Windows x64 及 Python 3.11 或更高版本。** 单用游戏内置指令无需执行本页步骤。自由对话需要推理程序和 Qwen 模型，神经音色还需要独立的语音包。安装器只下载你指定的运行库，不下载 Qwen 权重。

## 首次安装

[下载仓库 ZIP](https://github.com/PawPawt/carpet-aiplayer/archive/refs/heads/main.zip)，完整解压，退出游戏。在解压后的 `setup` 文件夹中打开普通 Windows 终端，根据硬件选择一条命令。无需管理员权限。安装前可先检查 [脚本](install.py)、[文件校验值](runtime.json) 和 [语音程序源码](../voice-runtime/voice.cpp)。

| 需要的功能 | 命令 |
| --- | --- |
| CPU 离线对话 | `python install.py cpu` |
| NVIDIA CUDA 加速，保留 CPU 回退 | `python install.py cpu cuda` |
| 2.2.1 的四种中文神经音色 | `python install.py voice` |
| 一次装好上述三种组件 | `python install.py cpu cuda voice` |

运行库按需从 [llama.cpp b13368](https://github.com/ggml-org/llama.cpp/releases/tag/b13368)、[sherpa-onnx 的 Kokoro 量化模型](https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models) 和 [sherpa-onnx-core 2.0.4](https://pypi.org/project/sherpa-onnx-core/2.0.4/) 下载。每个压缩包和要安装的文件都会校验 SHA-256。遇到同名但内容不同的文件，程序会停止，请先备份并检查版本。项目自带的 `voice.exe` 是本地语音程序，构建过程见[语音程序说明](../voice-runtime/运行程序说明.md)。上游项目分别适用各自的许可。

下载完后进入「模组 → carpet-aiplayer → 配置」，选择「仅本地」，再选择 Qwen 模型并确认下载。下载完成后点「使用」和「实测」。希望完全离线使用时，务必在第一次提问前设为「仅本地」或输入 `/ai offline`。模型与运行库首次下载仍需网络。7B 等分片模型由模组管理，不要自行拼接。

- CUDA 组件适用于兼容该版本运行库的 NVIDIA 驱动和显卡。请以「实测」显示的具体设备和加载层数为准。如果加载失败，已安装 CPU 组件时可选「自动」或「CPU」。
- 语音输入使用 Windows 简体中文桌面语音识别组件。语音合成在 CPU 上运行。2.2.1 在设置中选择音色后点「试听」，进入单人世界按 V 开始或结束对话。
- 旧版本功能各不相同，1.0.0 不需要这些组件。请按[对应版本说明](../README.md#全部版本)配置。

## 检查安装

在同一目录用 `python install.py cpu cuda voice --check` 只检查已安装文件。只装了 CPU 时改为 `python install.py cpu --check`。该操作不联网。已有官方原始压缩包时，可在安装命令后加 `--offline "压缩包目录"`，文件名须与脚本中的下载地址一致。

若游戏提示「没有找到本地推理程序」，请在启动 Minecraft 的同一个 Windows 账号下检查以下文件。路径被应用容器重定向时，请从普通 Windows 终端运行安装器。无需删除已有的模型、账号或配置。

| 文件 | 相对于 `%LOCALAPPDATA%\CarpetCompanion` 的位置 |
| --- | --- |
| CPU 推理程序 | `offline-qwen\llama-completion.exe` |
| CUDA 推理程序 | `offline-qwen\cuda-b13368\llama-completion.exe` |
| 中文朗读程序 | `voice-kokoro\voice.exe` |
| 游戏下载的模型 | `offline-qwen\models` |
