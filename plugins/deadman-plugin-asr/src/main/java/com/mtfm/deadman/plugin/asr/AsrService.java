package com.mtfm.deadman.plugin.asr;

import java.util.Base64;
import java.util.UUID;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.profile.ClientProfile;
import com.tencentcloudapi.common.profile.HttpProfile;
import com.tencentcloudapi.asr.v20190614.AsrClient;
import com.tencentcloudapi.asr.v20190614.models.SentenceRecognitionRequest;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.mtfm.deadman.common.exception.BusinessException;
import com.mtfm.deadman.common.result.ResultCode;

/** 可复用的一句话识别插件，不保存录音或识别正文，不绑定业务用户体系。 */
public class AsrService {
    /** 插件配置 */
    private final AsrProperties properties;

    /** @param properties 服务端凭据及识别模型 */
    public AsrService(AsrProperties properties) {
        this.properties = properties;
    }

    /**
     * 将不超过 60 秒的 MP3 音频转为文本。
     *
     * @param audio MP3 原始字节
     * @return 识别正文
     */
    public String recognize(byte[] audio) {
        if (audio == null || audio.length == 0 || audio.length > 2 * 1024 * 1024)
            throw new BusinessException(ResultCode.BAD_REQUEST, "录音为空或超过2MB，请分段录入");
        if (properties.getSecretId() == null || properties.getSecretKey() == null)
            throw new BusinessException(ResultCode.BAD_REQUEST, "语音识别尚未配置");
        var http = new HttpProfile();
        http.setConnTimeout(5);
        http.setReadTimeout(30);
        var profile = new ClientProfile();
        profile.setHttpProfile(http);
        var client = new AsrClient(new Credential(properties.getSecretId(), properties.getSecretKey()), "", profile);
        var request = new SentenceRecognitionRequest();
        request.setEngSerViceType(properties.getEngine());
        request.setSourceType(1L);
        request.setVoiceFormat("mp3");
        // request.setUsrAudioKey(UUID.randomUUID().toString());
        request.setData(Base64.getEncoder().encodeToString(audio));
        request.setDataLen((long) audio.length);
        try {
            return client.SentenceRecognition(request).getResult();
        } catch (TencentCloudSDKException ex) {
            // 不向客户端和日志暴露凭据、音频或供应商原始响应。
            throw new BusinessException(ResultCode.BAD_REQUEST, "语音识别失败，请稍后重试");
        }
    }
}
