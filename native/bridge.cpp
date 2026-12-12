#include <jni.h>
#include <android/log.h>
#include <llm/llm.hpp>
#include <memory>
#include <sstream>
#include <stdexcept>
using MNN::Transformer::Llm;
namespace {
std::string bytes(JNIEnv* e,jbyteArray a){if(!a)throw std::runtime_error("Missing bytes"); auto n=e->GetArrayLength(a);std::string out(n,'\0');if(n)e->GetByteArrayRegion(a,0,n,reinterpret_cast<jbyte*>(&out[0]));return out;}
void fail(JNIEnv* e,const char* stage,const char* detail){__android_log_print(ANDROID_LOG_ERROR,"RecruitMNN","%s: %s",stage,detail);if(!e->ExceptionCheck()){std::string msg=std::string(stage)+": "+detail;for(char& c:msg)if(static_cast<unsigned char>(c)<32||static_cast<unsigned char>(c)>126)c='?';if(msg.size()>160)msg.resize(160);e->ThrowNew(e->FindClass("java/lang/IllegalStateException"),msg.c_str());}}
struct Deleter{void operator()(Llm* p)const{if(p)Llm::destroy(p);}};
}
extern "C" JNIEXPORT jlong JNICALL Java_sbr_recruitlens_devicetest_NativeMnn_open(JNIEnv* e,jclass,jbyteArray path){try{std::unique_ptr<Llm,Deleter> llm(Llm::createLLM(bytes(e,path)));if(!llm)throw std::runtime_error("createLLM returned null");if(!llm->load())throw std::runtime_error("load returned false; check model graph, weights, tokenizer and runtime config");return reinterpret_cast<jlong>(llm.release());}catch(const std::exception& x){fail(e,"MNN load",x.what());return 0;}catch(...){fail(e,"MNN load","unknown native exception");return 0;}}
extern "C" JNIEXPORT jbyteArray JNICALL Java_sbr_recruitlens_devicetest_NativeMnn_generate(JNIEnv* e,jclass,jlong handle,jbyteArray input){try{auto* llm=reinterpret_cast<Llm*>(handle);if(!llm)throw std::runtime_error("handle");llm->reset();std::ostringstream out;llm->response(bytes(e,input),&out,nullptr,128);auto s=out.str();if(s.empty())throw std::runtime_error("empty generation");if(s.size()>65536)throw std::runtime_error("output budget");auto a=e->NewByteArray(static_cast<jsize>(s.size()));if(a&&!s.empty())e->SetByteArrayRegion(a,0,static_cast<jsize>(s.size()),reinterpret_cast<const jbyte*>(s.data()));return a;}catch(const std::exception& x){fail(e,"MNN generate",x.what());return nullptr;}catch(...){fail(e,"MNN generate","unknown native exception");return nullptr;}}
extern "C" JNIEXPORT void JNICALL Java_sbr_recruitlens_devicetest_NativeMnn_close(JNIEnv*,jclass,jlong handle){Deleter{}(reinterpret_cast<Llm*>(handle));}

extern "C" JNIEXPORT jbyteArray JNICALL Java_sbr_recruitlens_devicetest_NativeMnn_generateImage(JNIEnv* e,jclass,jlong handle,jbyteArray image,jboolean textRecognition){
 try{
  auto* llm=reinterpret_cast<Llm*>(handle);if(!llm)throw std::runtime_error("Missing vision handle");
  auto path=bytes(e,image);if(path.empty()||path.find_first_of("<>\r\n")!=std::string::npos)throw std::runtime_error("Invalid local image path");
  llm->reset();std::ostringstream out;
  MNN::Transformer::MultimodalPrompt prompt;
  prompt.prompt_template="<img>"+path+"</img>\n"+(textRecognition?"Text Recognition:":"Describe only visible elements of this synthetic portfolio image: objects, layout, colors and visible text. Do not infer identity, ability or quality. /no_think");
  llm->response(prompt,&out,nullptr,128);
  const auto* ctx=llm->getContext();
  if(!ctx||ctx->vision_us<=0||ctx->pixels_mp<=0||ctx->status==MNN::Transformer::LlmStatus::INTERNAL_ERROR)throw std::runtime_error("Vision encoder not confirmed");
  auto s=out.str();if(s.empty()||s.size()>65536)throw std::runtime_error("Invalid vision output");
  auto a=e->NewByteArray(static_cast<jsize>(s.size()));if(a)e->SetByteArrayRegion(a,0,static_cast<jsize>(s.size()),reinterpret_cast<const jbyte*>(s.data()));return a;
 }catch(const std::exception& x){fail(e,"MNN vision",x.what());return nullptr;}catch(...){fail(e,"MNN vision","unknown native exception");return nullptr;}
}
