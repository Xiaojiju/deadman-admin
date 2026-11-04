package com.mtfm.deadman.plugin.asr;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import com.tencentcloudapi.asr.v20190614.AsrClient;
import com.tencentcloudapi.asr.v20190614.models.SentenceRecognitionRequest;
import com.tencentcloudapi.asr.v20190614.models.SentenceRecognitionResponse;
import com.mtfm.deadman.common.exception.BusinessException;

/** 验证音频大小校验及腾讯 SDK 请求协议，不调用真实收费接口。 */
class AsrServiceTest {
    /** 空文件和超过大小限制必须在调用供应商前拒绝。 */
    @Test
    void rejectsInvalidAudio() {
        var service = new AsrService(new AsrProperties());
        assertThrows(BusinessException.class, () -> service.recognize(new byte[0]));
        assertThrows(BusinessException.class, () -> service.recognize(new byte[2 * 1024 * 1024 + 1]));
    }

    /** 原始长度、Base64 和格式正确，识别文本原样返回。 */
    @Test
    void sendsAudioAndReturnsText() throws Exception {
        var properties = new AsrProperties();
        properties.setSecretId("test");
        properties.setSecretKey("test");
        try (var mocked = mockConstruction(AsrClient.class, (client, context) -> {
            var result = new SentenceRecognitionResponse();
            result.setResult("测试语音");
            when(client.SentenceRecognition(any())).thenReturn(result);
        })) {
            assertEquals("测试语音", new AsrService(properties).recognize(new byte[] {1, 2, 3}));
            var request = ArgumentCaptor.forClass(SentenceRecognitionRequest.class);
            verify(mocked.constructed().get(0)).SentenceRecognition(request.capture());
            assertEquals("AQID", request.getValue().getData());
            assertEquals(3L, request.getValue().getDataLen());
            assertEquals("mp3", request.getValue().getVoiceFormat());
        }
    }
}
