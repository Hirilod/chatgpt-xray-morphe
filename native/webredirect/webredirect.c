#include <jni.h>
#include <errno.h>
#include <stddef.h>
#include <sys/socket.h>
#include <sys/prctl.h>
#include <sys/syscall.h>
#include <unistd.h>
#include <dirent.h>
#include <stdlib.h>
#include <arpa/inet.h>
#include <linux/filter.h>
#include <linux/seccomp.h>
#include <linux/io_uring.h>
#include <android/log.h>
#include <bytehook.h>
#include <string.h>
#include <pthread.h>
#include <fcntl.h>

/* Experimental provider-specific socket bridge. Not a security boundary. */
static bool is_webview_lib(const char *path, void *arg) {
    (void)arg;
    return path && (strstr(path,"webviewchromium") || strstr(path,"monochrome") || strstr(path,"trichrome"));
}
static int web_control_fd=-1;
static pthread_mutex_t web_control_lock=PTHREAD_MUTEX_INITIALIZER;
static unsigned char web_fds[65536];
static bool is_unix_stream_fd(int fd) {
    struct sockaddr_storage address;socklen_t address_len=sizeof(address),kind_len=sizeof(int);int kind=0;
    return getsockname(fd,(struct sockaddr *)&address,&address_len)==0&&address.ss_family==AF_UNIX&&
        getsockopt(fd,SOL_SOCKET,SO_TYPE,&kind,&kind_len)==0&&kind==SOCK_STREAM;
}
static int acquire_web_channel(void) {
    int result=-1;unsigned char byte=1;char ancillary[CMSG_SPACE(sizeof(int))];struct iovec io={.iov_base=&byte,.iov_len=1};
    struct msghdr msg={0};msg.msg_iov=&io;msg.msg_iovlen=1;msg.msg_control=ancillary;msg.msg_controllen=sizeof(ancillary);
    pthread_mutex_lock(&web_control_lock);
    if(write(web_control_fd,&byte,1)==1&&recvmsg(web_control_fd,&msg,MSG_CMSG_CLOEXEC)==1){struct cmsghdr *c=CMSG_FIRSTHDR(&msg);if(c&&c->cmsg_level==SOL_SOCKET&&c->cmsg_type==SCM_RIGHTS&&c->cmsg_len==CMSG_LEN(sizeof(int))){memcpy(&result,CMSG_DATA(c),sizeof(result));if((msg.msg_flags&MSG_CTRUNC)||!is_unix_stream_fd(result)){close(result);result=-1;}}}
    pthread_mutex_unlock(&web_control_lock);return result;
}
static void observed_hook(bytehook_stub_t stub,int status,const char *path,const char *sym,void *new_func,void *old_func,void *arg) {
    (void)stub;(void)path;(void)new_func;(void)old_func;(void)arg;
    (void)status;(void)sym;
}
static int observed_socket(int domain,int type,int protocol) {
    int result;
    if(web_control_fd>=0&&(domain==AF_INET||domain==AF_INET6)){
        if((type&0xf)!=SOCK_STREAM){errno=EACCES;result=-1;}
        else {result=acquire_web_channel();if(result>=0&&result<(int)sizeof(web_fds)){__atomic_store_n(&web_fds[result],1,__ATOMIC_RELEASE);if(type&SOCK_NONBLOCK)fcntl(result,F_SETFL,fcntl(result,F_GETFL)|O_NONBLOCK);}else {if(result>=0)close(result);errno=EACCES;result=-1;}}
    }else result=BYTEHOOK_CALL_PREV(observed_socket,int (*)(int,int,int),domain,type,protocol);
    
    BYTEHOOK_POP_STACK();return result;
}
static int observed_connect(int fd,const struct sockaddr *addr,socklen_t len) {
    int result;
    if(web_control_fd>=0&&fd>=0&&fd<(int)sizeof(web_fds)&&__atomic_load_n(&web_fds[fd],__ATOMIC_ACQUIRE)&&is_unix_stream_fd(fd)&&addr&&len>=sizeof(struct sockaddr_in)&&addr->sa_family==AF_INET){
        const struct sockaddr_in *v4=(const struct sockaddr_in *)addr;
        if(v4->sin_addr.s_addr==htonl(INADDR_LOOPBACK)&&v4->sin_port==htons(19283)){result=0;}else {errno=EACCES;result=-1;}
    }else result=BYTEHOOK_CALL_PREV(observed_connect,int (*)(int,const struct sockaddr *,socklen_t),fd,addr,len);
    
    BYTEHOOK_POP_STACK();return result;
}
JNIEXPORT jint JNICALL Java_app_template_extension_ExperimentalWebNative_start(JNIEnv *env,jclass type,jobject fdObject) {
    (void)type;
    if(web_control_fd >= 0 || !fdObject) return -1;
    jclass c=(*env)->GetObjectClass(env,fdObject);
    jfieldID f=(*env)->GetFieldID(env,c,"descriptor","I");
    if(!f) return -1;
    int fd=(*env)->GetIntField(env,fdObject,f);
    if(!is_unix_stream_fd(fd)) return -1;
    if(bytehook_init(BYTEHOOK_MODE_AUTOMATIC,false)!=0) return -1;
    web_control_fd=fd;
    bytehook_stub_t a=bytehook_hook_partial(is_webview_lib,NULL,NULL,"socket",(void*)observed_socket,observed_hook,NULL);
    bytehook_stub_t b=bytehook_hook_partial(is_webview_lib,NULL,NULL,"connect",(void*)observed_connect,observed_hook,NULL);
    return a&&b?0:-1;
}
