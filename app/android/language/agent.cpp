#include <jni.h>
#include <llama.h>
#include <memory>
#include <mutex>
#include <vector>
#include <string>
#include <atomic>
static std::atomic<bool> aborted{false};
extern "C" JNIEXPORT void JNICALL Java_ai_savi4_Language_stop(JNIEnv*,jclass){aborted=true;}
extern "C" JNIEXPORT jbyteArray JNICALL Java_ai_savi4_Language_infer(JNIEnv* env,jclass,jstring file,jbyteArray message,jint limit){
    static std::once_flag setup;
    std::call_once(setup,[]{llama_backend_init();});
    aborted=false;
    auto p=llama_model_default_params();p.n_gpu_layers=0;
    const char* path=env->GetStringUTFChars(file,nullptr);
    std::unique_ptr<llama_model,decltype(&llama_model_free)> model(llama_model_load_from_file(path,p),llama_model_free);
    env->ReleaseStringUTFChars(file,path);
    if(!model||aborted)return nullptr;
    auto params=llama_context_default_params();
    params.n_ctx=1536;params.n_batch=1536;params.n_ubatch=64;params.n_threads=1;params.n_threads_batch=1;
    params.abort_callback=[](void*){return aborted.load();};
    std::unique_ptr<llama_context,decltype(&llama_free)> ctx(llama_init_from_model(model.get(),params),llama_free);
    if(!ctx)return nullptr;
    auto vocab=llama_model_get_vocab(model.get());
    int len=env->GetArrayLength(message);
    std::vector<char> str(len);
    env->GetByteArrayRegion(message,0,len,(jbyte*)str.data());
    std::vector<llama_token> ids(1536);
    int count=llama_tokenize(vocab,str.data(),len,ids.data(),ids.size(),true,true);
    if(count<=0||count+limit>=1536)return nullptr;
    std::unique_ptr<llama_sampler,decltype(&llama_sampler_free)> sampler(llama_sampler_init_greedy(),llama_sampler_free);
    std::string out;
    for(int step=0;step<limit&&!aborted;step++){
        if(llama_decode(ctx.get(),llama_batch_get_one(ids.data(),count)))return nullptr;
        auto id=llama_sampler_sample(sampler.get(),ctx.get(),-1);
        if(llama_vocab_is_eog(vocab,id))break;
        char buf[512];int n=llama_token_to_piece(vocab,id,buf,sizeof(buf),0,false);
        if(n<0)return nullptr;
        out.append(buf,n);ids[0]=id;count=1;
    }
    auto bytes=env->NewByteArray(out.size());
    if(bytes)env->SetByteArrayRegion(bytes,0,out.size(),(const jbyte*)out.data());
    return bytes;
}
