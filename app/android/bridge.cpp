#include <jni.h>
#include <stable-diffusion.h>
#include <atomic>
#include <mutex>
#include <vector>
#include <cstring>
static std::atomic<int> step{0};
static std::mutex lock;
static sd_ctx_t* active=nullptr;
static void progress(const sd_generation_progress_t* p,void*) {
    if(p->stage && !strcmp(p->stage,"sampling")) step=p->completed;
}
extern "C" JNIEXPORT jint JNICALL Java_ai_savi4_Main_tick(JNIEnv*,jobject,jboolean stop){
    std::lock_guard<std::mutex> guard(lock);
    if(stop && active) sd_cancel_generation(active,SD_CANCEL_ALL);
    return step;
}
extern "C" JNIEXPORT jintArray JNICALL Java_ai_savi4_Main_render(JNIEnv* e,jobject,jstring path,jstring prompt,jint w,jint h,jint steps,jint seed,jintArray pixels){
    step=0;
    auto c=sd_ctx_opt_create();
    auto g=sd_img_gen_opt_create();
    sd_ctx_t* ctx=nullptr;
    sd_result_t* r=nullptr;
    jintArray out=nullptr;
    auto file=e->GetStringUTFChars(path,nullptr);
    auto text=e->GetStringUTFChars(prompt,nullptr);
    bool ready=!pixels;
    if(g && pixels && e->GetArrayLength(pixels)==w*h){
        std::vector<jint> argb(w*h);
        e->GetIntArrayRegion(pixels,0,w*h,argb.data());
        std::vector<unsigned char> rgb(w*h*3);
        for(int i=0;i<w*h;i++){
            rgb[3*i]=argb[i]>>16;
            rgb[3*i+1]=argb[i]>>8;
            rgb[3*i+2]=argb[i];
        }
        int64_t shape[]={3,w,h};
        auto tensor=sd_tensor_create(SD_TENSOR_U8,3,shape,rgb.data(),rgb.size());
        ready=tensor && !sd_opt_set_tensor(g,"init_image",tensor) && !sd_opt_set_float(g,"strength",0.55);
        sd_tensor_free(tensor);
    }
    if(ready && c && g && !sd_opt_set_string(c,"model_path",file) &&
       !sd_opt_set_int(c,"n_threads",4) && !sd_opt_set_bool(c,"run_once",true) &&
       !sd_opt_set_bool(c,"enable_mmap",true) && !sd_ctx_create(c,&ctx) &&
       !sd_opt_set_string(g,"prompt",text) && !sd_opt_set_int(g,"width",w) &&
       !sd_opt_set_int(g,"height",h) && !sd_opt_set_int(g,"seed",seed) &&
       !sd_opt_set_int(g,"sample.steps",steps) && !sd_opt_set_string(g,"sample.method","euler")){
        {std::lock_guard<std::mutex> guard(lock);active=ctx;}
        sd_ctx_set_progress_callback(ctx,progress,nullptr,nullptr);
        if(!sd_generate_image(ctx,g,&r) && sd_result_get_image_count(r)){
            auto t=sd_result_get_image(r,0);
            if(t && sd_tensor_type(t)==SD_TENSOR_U8 && sd_tensor_byte_size(t)==3*w*h){
                auto p=(const unsigned char*)sd_tensor_data(t);
                out=e->NewIntArray(w*h);
                if(out){
                    auto a=e->GetIntArrayElements(out,nullptr);
                    if(a){
                        for(int i=0;i<w*h;i++,p+=3) a[i]=0xff000000|(p[0]<<16)|(p[1]<<8)|p[2];
                        e->ReleaseIntArrayElements(out,a,0);
                    }
                }
            }
        }
        {std::lock_guard<std::mutex> guard(lock);active=nullptr;}
    }
    e->ReleaseStringUTFChars(path,file);
    e->ReleaseStringUTFChars(prompt,text);
    sd_result_free(r);sd_ctx_free(ctx);sd_opt_free(c);sd_opt_free(g);
    step=0;
    return out;
}
