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

/* Test-only observation of WebView's own native socket calls. */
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
    if(status==BYTEHOOK_STATUS_CODE_OK)__android_log_print(ANDROID_LOG_INFO,"XrayWebHook","HOOKED_%s",sym);
}
static int observed_socket(int domain,int type,int protocol) {
    int result;
    if(web_control_fd>=0&&(domain==AF_INET||domain==AF_INET6)){
        if((type&0xf)!=SOCK_STREAM){errno=EACCES;result=-1;}
        else {result=acquire_web_channel();if(result>=0&&result<(int)sizeof(web_fds)){__atomic_store_n(&web_fds[result],1,__ATOMIC_RELEASE);if(type&SOCK_NONBLOCK)fcntl(result,F_SETFL,fcntl(result,F_GETFL)|O_NONBLOCK);__android_log_print(ANDROID_LOG_INFO,"XrayWebHook","REDIRECTED_SOCKET");}else {if(result>=0)close(result);errno=EACCES;result=-1;}}
    }else result=BYTEHOOK_CALL_PREV(observed_socket,int (*)(int,int,int),domain,type,protocol);
    if(domain==AF_INET||domain==AF_INET6)__android_log_print(ANDROID_LOG_INFO,"XrayWebHook","WEBVIEW_IP_SOCKET");
    BYTEHOOK_POP_STACK();return result;
}
static int observed_connect(int fd,const struct sockaddr *addr,socklen_t len) {
    int result;
    if(web_control_fd>=0&&fd>=0&&fd<(int)sizeof(web_fds)&&__atomic_load_n(&web_fds[fd],__ATOMIC_ACQUIRE)&&is_unix_stream_fd(fd)&&addr&&len>=sizeof(struct sockaddr_in)&&addr->sa_family==AF_INET){
        const struct sockaddr_in *v4=(const struct sockaddr_in *)addr;
        if(v4->sin_addr.s_addr==htonl(INADDR_LOOPBACK)&&v4->sin_port==htons(19283)){result=0;__android_log_print(ANDROID_LOG_INFO,"XrayWebHook","REDIRECTED_CONNECT");}else {errno=EACCES;result=-1;}
    }else result=BYTEHOOK_CALL_PREV(observed_connect,int (*)(int,const struct sockaddr *,socklen_t),fd,addr,len);
    if(addr&&(addr->sa_family==AF_INET||addr->sa_family==AF_INET6))__android_log_print(ANDROID_LOG_INFO,"XrayWebHook","WEBVIEW_IP_CONNECT");
    BYTEHOOK_POP_STACK();return result;
}
JNIEXPORT jint JNICALL Java_local_xraytest_WebLeakActivity_startNativeHookProbe(JNIEnv *env,jclass type) {
    (void)env;(void)type;
    bytehook_stub_t a=bytehook_hook_partial(is_webview_lib,NULL,NULL,"socket",(void*)observed_socket,observed_hook,NULL);
    bytehook_stub_t b=bytehook_hook_partial(is_webview_lib,NULL,NULL,"connect",(void*)observed_connect,observed_hook,NULL);
    return a&&b?0:-1;
}
JNIEXPORT jint JNICALL Java_local_xraytest_WebLeakActivity_startNativeRedirect(JNIEnv *env,jclass type,jobject fdObject) {
    jclass c=(*env)->GetObjectClass(env,fdObject);jfieldID f=(*env)->GetFieldID(env,c,"descriptor","I");
    if(!f)return -1;web_control_fd=(*env)->GetIntField(env,fdObject,f);
    return Java_local_xraytest_WebLeakActivity_startNativeHookProbe(env,type);
}

JNIEXPORT jint JNICALL Java_local_xraytest_StrictActivity_ioUringProbe(JNIEnv *env, jclass type) {
    (void)env; (void)type;
    struct io_uring_params params = {0};
    long fd = syscall(__NR_io_uring_setup, 1, &params);
    if (fd < 0) return -errno;
    close((int)fd);
    return 0;
}

JNIEXPORT jint JNICALL Java_local_xraytest_GuardActivity_installGuard(JNIEnv *env, jclass type) {
    (void)env; (void)type;
    struct sock_filter rules[] = {
        BPF_STMT(BPF_LD | BPF_W | BPF_ABS, offsetof(struct seccomp_data, nr)),
        BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, __NR_socket, 0, 4),
        BPF_STMT(BPF_LD | BPF_W | BPF_ABS, offsetof(struct seccomp_data, args[0])),
        BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, AF_INET, 1, 0),
        BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, AF_INET6, 0, 1),
        BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_ERRNO | EACCES),
        BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_ALLOW),
    };
    struct sock_fprog program = { .len = (unsigned short)(sizeof(rules) / sizeof(rules[0])), .filter = rules };
    if (prctl(PR_SET_NO_NEW_PRIVS, 1, 0, 0, 0) != 0) return -errno;
    long result = syscall(__NR_seccomp, SECCOMP_SET_MODE_FILTER, SECCOMP_FILTER_FLAG_TSYNC, &program);
    return result == 0 ? 0 : (result > 0 ? -10000 : -errno);
}

JNIEXPORT jint JNICALL Java_local_xraytest_BrokerHttpActivity_installGuard(JNIEnv *env, jclass type) {
    return Java_local_xraytest_GuardActivity_installGuard(env, type);
}

JNIEXPORT jint JNICALL Java_local_xraytest_OkHttpBridgeActivity_installGuard(JNIEnv *env, jclass type) {
    return Java_local_xraytest_GuardActivity_installGuard(env, type);
}

JNIEXPORT jint JNICALL Java_local_xraytest_GuardActivity_installStrictGuard(JNIEnv *env, jclass type) {
    (void)env; (void)type;
    struct sock_filter rules[] = {
        BPF_STMT(BPF_LD | BPF_W | BPF_ABS, offsetof(struct seccomp_data, nr)),
        /* io_uring can issue network operations inside the kernel, bypassing a
           syscall filter that only examines socket/connect. Block the entry
           points, including inherited rings, in guarded app processes. */
        BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, __NR_io_uring_setup, 0, 1),
        BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_ERRNO | EACCES),
        BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, __NR_io_uring_enter, 0, 1),
        BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_ERRNO | EACCES),
        BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, __NR_io_uring_register, 0, 1),
        BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_ERRNO | EACCES),
        BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, __NR_connect, 0, 1),
        BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_ERRNO | EACCES),
        BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, __NR_socket, 0, 5),
        BPF_STMT(BPF_LD | BPF_W | BPF_ABS, offsetof(struct seccomp_data, args[0])),
        BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, AF_INET, 0, 1),
        BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_ERRNO | EACCES),
        BPF_JUMP(BPF_JMP | BPF_JEQ | BPF_K, AF_INET6, 0, 1),
        BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_ERRNO | EACCES),
        BPF_STMT(BPF_RET | BPF_K, SECCOMP_RET_ALLOW),
    };
    struct sock_fprog program = { .len = (unsigned short)(sizeof(rules) / sizeof(rules[0])), .filter = rules };
    if (prctl(PR_SET_NO_NEW_PRIVS, 1, 0, 0, 0) != 0) return -errno;
    long result = syscall(__NR_seccomp, SECCOMP_SET_MODE_FILTER, SECCOMP_FILTER_FLAG_TSYNC, &program);
    return result == 0 ? 0 : (result > 0 ? -10000 : -errno);
}
JNIEXPORT jint JNICALL Java_local_xraytest_StrictActivity_installStrictGuard(JNIEnv *env, jclass type) {
    return Java_local_xraytest_GuardActivity_installStrictGuard(env, type);
}
JNIEXPORT jint JNICALL Java_local_xraytest_StrictXrayActivity_installStrictGuard(JNIEnv *env, jclass type) {
    return Java_local_xraytest_GuardActivity_installStrictGuard(env, type);
}
JNIEXPORT jint JNICALL Java_local_xraytest_StrictOkHttpActivity_installStrictGuard(JNIEnv *env, jclass type) {
    return Java_local_xraytest_GuardActivity_installStrictGuard(env, type);
}
JNIEXPORT jint JNICALL Java_local_xraytest_FdOkHttpActivity_installStrictGuard(JNIEnv *env, jclass type) {
    return Java_local_xraytest_GuardActivity_installStrictGuard(env, type);
}
JNIEXPORT jint JNICALL Java_local_xraytest_InheritedFdActivity_installStrictGuard(JNIEnv *env, jclass type) {
    return Java_local_xraytest_GuardActivity_installStrictGuard(env, type);
}
JNIEXPORT jint JNICALL Java_local_xraytest_WebLeakActivity_installStrictGuard(JNIEnv *env, jclass type) {
    return Java_local_xraytest_GuardActivity_installStrictGuard(env, type);
}
JNIEXPORT jint JNICALL Java_local_xraytest_SweepActivity_installStrictGuard(JNIEnv *env, jclass type) {
    return Java_local_xraytest_GuardActivity_installStrictGuard(env, type);
}
/* Test-only cleanup, not safe against concurrent FD races or all IPC paths. */
JNIEXPORT jint JNICALL Java_local_xraytest_SweepActivity_closeIpSockets(JNIEnv *env, jclass type) {
    (void)env; (void)type;
    DIR *dir = opendir("/proc/self/fd");
    if (!dir) return -errno;
    int closed = 0;
    struct dirent *entry;
    while ((entry = readdir(dir)) != NULL) {
        char *end = NULL;
        long num = strtol(entry->d_name, &end, 10);
        if (!end || *end != '\0' || num < 0 || num == dirfd(dir)) continue;
        struct sockaddr_storage addr;
        socklen_t len = sizeof(addr);
        if (getsockname((int)num, (struct sockaddr *)&addr, &len) == 0 &&
            (addr.ss_family == AF_INET || addr.ss_family == AF_INET6)) {
            if (shutdown((int)num, SHUT_RDWR) == 0) closed++;
        }
    }
    closedir(dir);
    return closed;
}
JNIEXPORT jint JNICALL Java_local_xraytest_StrictOkHttpActivity_closeIpSockets(JNIEnv *env, jclass type) {
    return Java_local_xraytest_SweepActivity_closeIpSockets(env, type);
}
JNIEXPORT jint JNICALL Java_local_xraytest_FdOkHttpActivity_closeIpSockets(JNIEnv *env, jclass type) {
    return Java_local_xraytest_SweepActivity_closeIpSockets(env, type);
}
JNIEXPORT jint JNICALL Java_local_xraytest_WebLeakActivity_closeIpSockets(JNIEnv *env, jclass type) {
    return Java_local_xraytest_SweepActivity_closeIpSockets(env, type);
}
JNIEXPORT jboolean JNICALL Java_local_xraytest_FdOkHttpActivity_isUnixStream(JNIEnv *env, jclass type, jobject fdObject) {
    (void)type;
    jclass c = (*env)->GetObjectClass(env, fdObject);
    jfieldID field = (*env)->GetFieldID(env, c, "descriptor", "I");
    if (!field) return JNI_FALSE;
    int fd = (*env)->GetIntField(env, fdObject, field), kind = 0;
    struct sockaddr_storage addr; socklen_t len = sizeof(addr), optlen = sizeof(kind);
    if (getsockname(fd, (struct sockaddr *)&addr, &len) != 0 || addr.ss_family != AF_UNIX) return JNI_FALSE;
    if (getsockopt(fd, SOL_SOCKET, SO_TYPE, &kind, &optlen) != 0 || kind != SOCK_STREAM) return JNI_FALSE;
    return JNI_TRUE;
}
JNIEXPORT jboolean JNICALL Java_app_template_extension_GuardBootstrap_isUnixStream(JNIEnv *env, jclass type, jobject fdObject) {
    return Java_local_xraytest_FdOkHttpActivity_isUnixStream(env, type, fdObject);
}
JNIEXPORT jint JNICALL Java_app_template_extension_GuardBootstrap_installStrictGuard(JNIEnv *env, jclass type) {
    return Java_local_xraytest_GuardActivity_installStrictGuard(env, type);
}
JNIEXPORT jint JNICALL Java_app_template_extension_GuardBootstrap_shutdownIpSockets(JNIEnv *env, jclass type) {
    return Java_local_xraytest_SweepActivity_closeIpSockets(env, type);
}
JNIEXPORT jint JNICALL Java_local_xraytest_SweepActivity_udpSendmsg(JNIEnv *env, jclass type, jint fd) {
    (void)env; (void)type;
    struct sockaddr_in target = { .sin_family = AF_INET, .sin_port = htons(9), .sin_addr.s_addr = htonl(INADDR_LOOPBACK) };
    char value = 42; struct iovec vec = { .iov_base = &value, .iov_len = 1 };
    struct msghdr message = { .msg_name = &target, .msg_namelen = sizeof(target), .msg_iov = &vec, .msg_iovlen = 1 };
    int result = sendmsg(fd, &message, 0);
    return result < 0 ? -errno : result;
}
JNIEXPORT jint JNICALL Java_local_xraytest_SweepActivity_udpCreate(JNIEnv *env, jclass type) {
    (void)env; (void)type; return socket(AF_INET, SOCK_DGRAM, 0);
}
JNIEXPORT void JNICALL Java_local_xraytest_SweepActivity_udpClose(JNIEnv *env, jclass type, jint fd) {
    (void)env; (void)type; close(fd);
}
