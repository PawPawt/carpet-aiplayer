/* Local Kokoro speech worker. Reads UTF-8 from anonymous stdin, writes mono PCM16LE.
   No text in process arguments. The JVM owns the pipes and closes the worker. */
#include "c-api.h"
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <fcntl.h>
#include <io.h>
#include <string>
#include <vector>
#include <windows.h>

static bool readall(void *buf, size_t n) {
    return fread(buf, 1, n, stdin) == n;
}
int main() {
    SetErrorMode(SEM_FAILCRITICALERRORS | SEM_NOGPFAULTERRORBOX | SEM_NOOPENFILEERRORBOX);
    _setmode(_fileno(stdin),_O_BINARY);
    _setmode(_fileno(stdout),_O_BINARY);
    SherpaOnnxOfflineTtsConfig config{};
    auto &m=config.model.kokoro;
    m.model="model.int8.onnx";m.voices="voices.bin";m.tokens="tokens.txt";
    m.data_dir="";m.lexicon="lexicon-us-en.txt,lexicon-zh.txt";
    m.length_scale=1.0f;m.lang="";m.dict_dir="";
    config.model.num_threads=5;config.model.provider="cpu";
    config.rule_fsts="phone-zh.fst,date-zh.fst,number-zh.fst";
    config.max_num_sentences=1;config.silence_scale=0.85f;
    const auto *tts=SherpaOnnxCreateOfflineTts(&config);
    if (!tts) return 3;
    int32_t header[3];
    while(readall(header,sizeof(header))) {
        int32_t sid=header[0],rate=header[1],length=header[2];
        if(sid<3||sid>102||rate<75||rate>140||length<=0||length>4096) break;
        std::string text(length,' ');
        if(!readall(text.data(),text.size())) break;
        SherpaOnnxGenerationConfig cfg{};
        cfg.sid=sid;cfg.speed=rate/100.f;cfg.silence_scale=.85f;
        auto *audio=SherpaOnnxOfflineTtsGenerateWithConfig(tts,text.c_str(),&cfg,nullptr,nullptr);
        if(!audio||audio->n<1||audio->n>24000*95||audio->sample_rate!=24000){
            if(audio)SherpaOnnxDestroyOfflineTtsGeneratedAudio(audio);
            int32_t no=0;fwrite(&no,4,1,stdout);fflush(stdout);continue;
        }
        int n=audio->n;const float *x=audio->samples;
        int start=0,end=n;
        while(start<end && std::abs(x[start])<.0025f) ++start;
        while(end>start && std::abs(x[end-1])<.0025f) --end;
        start=std::max(0,start-840);end=std::min(n,end+2300);
        float peak=0;double sum=0;
        for(int i=start;i<end;i++){ peak=std::max(peak,std::abs(x[i]));sum+=double(x[i])*x[i]; }
        const float rms=std::sqrt(sum/std::max(end-start,1));
        float gain=std::min({2.5f,.93f/std::max(.01f,peak),.145f/std::max(.001f,rms)});
        std::vector<int16_t> pcm(end-start);
        for(int i=start;i<end;i++){
            float fade=std::min(1.0f,std::min(i-start,end-1-i)/100.0f);
            pcm[i-start]=(int16_t)std::lround(32767.f*std::clamp(x[i]*gain*fade,-1.f,1.f));
        }
        SherpaOnnxDestroyOfflineTtsGeneratedAudio(audio);
        int32_t bytes=static_cast<int32_t>(pcm.size()*2);
        if(fwrite(&bytes,4,1,stdout)!=1||fwrite(pcm.data(),1,bytes,stdout)!=size_t(bytes)||fflush(stdout)) break;
    }
    SherpaOnnxDestroyOfflineTts(tts);
    return 0;
}
