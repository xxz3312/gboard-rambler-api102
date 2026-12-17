# Gboard 18.8.4 适配记录

测试版本为 Gboard Rambler 0.2.9。参考 [PixelBoard 1.4.2](https://github.com/Akshayykadam/PixelBoard/tree/34ced6b39e3e274b43de37a58f335835f1bed863)。当前模块通过 LSPosed API 102 在原版 Gboard 进程运行。此分支未发布正式版。

## 核验范围

使用提供的 Gboard 18.8.4.1022711984-release-arm64-v8a，版本代码 176125094，SHA-256 为
`b3d2f1f95e223c86eae979e04e6f89ad5be83b8599249d423f4771efb993b12d`。静态分析确认了以下接口，尚未在手机上验证 Hook 加载、云端结果和视图效果。

| 功能 | 18.8.4 | 18.6.9 |
| --- | --- | --- |
| 听写回调 | fiw.j(abhz, smi, String) | ffh.j(aaks, sao, String) |
| 翻译预览与插入 | kmd.al / K | kfp.ak / I |
| 长文本分段 | kle.e | keq.e |
| 剪贴板清理与列表 | ClipboardKeyboard.ap / fse / fsi | ClipboardKeyboard.W / fob / fof |
| 截图观察器 | fsn.v / s | fok.q / n |
| 主题偏好 | qzo.I 和 cgm.d / i | qpn.I 和 cei.d / i |
| 撤销记录 | sei.t | rsx.t |

18.8.4 的语音设置六个目标、最小化和恢复按钮的十二个方法、两个文字资源和顶部按钮槽均通过静态检查。剪贴板时限读取方法唯一命中 fsi.a。可用 .github/scripts 下的 audit-gboard-selector.py、audit-gboard-controls.py、audit-gboard-retention.py 复核。安装 androguard 后将 APK 作为首个参数传入，按钮检查另需设置 AAPT2 环境变量指向 Android SDK 的 aapt2。

## 使用和限制

- 新开关默认关闭。保存后重启 Gboard，在模块运行详情查看 EXTENSIONS 和 DICTATION_REPAIR。安装成功仅表示目标方法已找到。
- 逐字听写和自定义指令在模块设置中调整。自定义指令会发送至听写服务。优先测试连续重复、移动光标后听写、选中文字改写，以及切换语音后已有内容是否保留。
- 剪贴板翻译预览会在打开翻译面板时把普通剪贴板文本交给 Gboard 翻译。密码、禁用个性化学习的编辑框和标记为敏感的剪贴板内容不自动读取。长文本翻译通过当前翻译服务分段请求，服务端仍可能限流。
- 扩展剪贴板列表继续使用原生时限筛选和固定项，合计最多 100 条。仅在原生列表前缀匹配时扩展。清空全部会删除固定项。扩展撤销记录仅作用于当前编辑会话，长文编辑可能增加内存占用。
- 自定义主题入口在 Gboard 主题页面。仅管理模块导入的文件。预览、应用和删除在独立弹窗完成，键形使用模块的圆角键设置。导入文件上限 12 MiB，单层解压上限 24 MiB。
- 未移植上游重新打包键盘、修改应用包名、独立键盘安装与签名相关逻辑。更新检查及分享对象是本模块。未知版本跳过依赖精确混淆签名的扩展。
