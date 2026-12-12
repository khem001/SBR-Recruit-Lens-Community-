#include <jni.h>
#include <string>
#include <memory>
#include <vector>
#include <stdexcept>
#include <mutex>
#include "llama.h"
#include "mtmd.h"
#include "mtmd-helper.h"
static std::once_flag backend;
static std::mutex run_lock;
static std::string bytes(JNIEnv* e,jbyteArray a){
 if(!a)throw std::runtime_error("Missing input");jsize n=e->GetArrayLength(a);
 std::string s(n,'\0');e->GetByteArrayRegion(a,0,n,reinterpret_cast<jbyte*>(s.data()));return s;
}
extern "C" JNIEXPORT jbyteArray JNICALL Java_sbr_recruitlens_devicetest_TyphoonLocal_infer(JNIEnv* e,jclass,jbyteArray model,jbyteArray projector,jbyteArray image,jbyteArray instruction,jobject stop){
 std::lock_guard<std::mutex> lock(run_lock);
 try{
  jclass cls=e->GetObjectClass(stop);jmethodID get=e->GetMethodID(cls,"get","()Z");if(!get)throw std::runtime_error("Cancellation unavailable");
  auto check=[&](){if(e->CallBooleanMethod(stop,get))throw std::runtime_error("Cancelled");};
  check();std::call_once(backend,[](){llama_backend_init();});
  auto mp=llama_model_default_params();mp.n_gpu_layers=0;
  std::unique_ptr<llama_model,decltype(&llama_model_free)> lm(llama_model_load_from_file(bytes(e,model).c_str(),mp),llama_model_free);
  if(!lm)throw std::runtime_error("Typhoon GGUF load failed");check();
  auto cp=llama_context_default_params();cp.n_ctx=8192;cp.n_batch=512;cp.n_ubatch=512;cp.n_threads=4;cp.n_threads_batch=4;
  std::unique_ptr<llama_context,decltype(&llama_free)> lc(llama_init_from_model(lm.get(),cp),llama_free);if(!lc)throw std::runtime_error("Context load failed");
  auto vp=mtmd_context_params_default();vp.use_gpu=false;vp.n_threads=4;vp.image_max_tokens=4096;vp.warmup=false;vp.print_timings=false;
  std::unique_ptr<mtmd_context,decltype(&mtmd_free)> vc(mtmd_init_from_file(bytes(e,projector).c_str(),lm.get(),vp),mtmd_free);if(!vc)throw std::runtime_error("Image encoder load failed");check();
  auto loaded=mtmd_helper_bitmap_init_from_file(vc.get(),bytes(e,image).c_str(),false,mtmd_helper_init_opt_default());
  std::unique_ptr<mtmd_bitmap,decltype(&mtmd_bitmap_free)> bmp(loaded.bitmap,mtmd_bitmap_free);
  if(!bmp||loaded.video_ctx)throw std::runtime_error("Expected one PNG image");
  std::string prompt="<|im_start|>user\n"+std::string(mtmd_default_marker())+bytes(e,instruction)+"<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n";
  mtmd_input_text input{prompt.c_str(),prompt.size(),true,true};const mtmd_bitmap* images[]={bmp.get()};
  std::unique_ptr<mtmd_input_chunks,decltype(&mtmd_input_chunks_free)> chunks(mtmd_input_chunks_init(),mtmd_input_chunks_free);
  if(!chunks||mtmd_tokenize(vc.get(),chunks.get(),&input,images,1)!=0)throw std::runtime_error("Image tokenization failed");
  if(mtmd_helper_get_n_tokens(chunks.get())>6144)throw std::runtime_error("Page exceeds lab context");
  llama_pos past=0;if(mtmd_helper_eval_chunks(vc.get(),lc.get(),chunks.get(),0,0,512,true,&past)!=0)throw std::runtime_error("Image encoding failed");
  check();auto vocab=llama_model_get_vocab(lm.get());std::unique_ptr<llama_sampler,decltype(&llama_sampler_free)> sampler(llama_sampler_init_greedy(),llama_sampler_free);
  std::string result;bool finished=false;
  for(int i=0;i<2048;i++){check();llama_token tok=llama_sampler_sample(sampler.get(),lc.get(),-1);if(llama_vocab_is_eog(vocab,tok)){finished=true;break;}
   char piece[512];int n=llama_token_to_piece(vocab,tok,piece,sizeof(piece),0,false);if(n<0)throw std::runtime_error("Token too large");result.append(piece,n);if(result.size()>240000)throw std::runtime_error("Output too large");
   llama_batch batch=llama_batch_init(1,0,1);batch.n_tokens=1;batch.token[0]=tok;batch.pos[0]=past++;batch.n_seq_id[0]=1;batch.seq_id[0][0]=0;batch.logits[0]=true;
   int rc=llama_decode(lc.get(),batch);llama_batch_free(batch);if(rc!=0)throw std::runtime_error("Token decode failed");
  }
  if(!finished)throw std::runtime_error("OCR output truncated");check();
  jbyteArray out=e->NewByteArray(static_cast<jsize>(result.size()));if(!out)return nullptr;e->SetByteArrayRegion(out,0,result.size(),reinterpret_cast<const jbyte*>(result.data()));return out;
 }catch(const std::exception& ex){if(!e->ExceptionCheck())e->ThrowNew(e->FindClass("java/io/IOException"),ex.what());return nullptr;}catch(...){if(!e->ExceptionCheck())e->ThrowNew(e->FindClass("java/io/IOException"),"Typhoon runtime failed");return nullptr;}
}
