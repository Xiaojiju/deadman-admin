# 腾讯 ASR 插件

独立提供 `AsrService.recognize(byte[])`，不依赖 WGB、不持久化录音或识别文字。
使用腾讯 `SentenceRecognition`，MP3 单段最多 60 秒；插件限制原文件 2MB，以保证 Base64 后低于接口的 3MB 限制。长文本可多次录入追加。

配置前缀 `deadman.plugin.asr`：`enabled`、`secret-id`、`secret-key`、`engine`（默认 `16k_zh`）。环境变量示例见启动模块 `application-example.yaml`；真实凭据仅放部署环境或 Git 忽略的本机配置。

WGB 业务桥接接口：`POST /client/api/wgb/asr/recognize`，multipart 字段 `file`，必须使用用户端 JWT，返回 `data.text`。业务端使用统一上传层处理鉴权与 Token 刷新，不经过公开文件存储。

App 发布描述、个人介绍、评价、投诉、发薪备注提供语音输入；录音结束后追加识别文字，可继续编辑。录音需要 HBuilderX/运行基座支持 `uni.getRecorderManager`，Android 需麦克风权限；更新原生能力后需重新打包。Web 不支持该原生录音 API，会提示使用 App。

腾讯云账号需开通语音识别及对应模型，并授权调用 SentenceRecognition。自动测试不调用真实收费接口；上线前需用目标手机验证授权、录音编码及实际识别。

官方接口：https://cloud.tencent.com/document/api/1093/35646
