#include "server.h"
#include <sys/time.h>
#include <stddef.h>

SocketServer::SocketServer(){
    isCreated = false;
    listenfd = -1;
    acceptfd = -1;
}

bool SocketServer::Create() {
    isCreated = (listenfd = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0)) >= 0;
    return isCreated;
}

bool SocketServer::Bind(const std::string& name) {
    // Abstract namespace: leading NUL + caller supplied name. The name is
    // generated per launch, so /proc/net/unix never shows a stable fingerprint.
    if (name.empty() || name.size() >= SOCKET_NAME_MAX) return false;

    memset(socket_name, 0, sizeof(socket_name));
    socket_name[0] = '\0';
    memcpy(&socket_name[1], name.c_str(), name.size());

    memset(&addr_server, 0, sizeof(addr_server));
    addr_server.sun_family = AF_UNIX; // Unix Domain instead of AF_INET IP domain
    memcpy(addr_server.sun_path, socket_name, 1 + name.size());

    socklen_t len = (socklen_t)(offsetof(sockaddr_un, sun_path) + 1 + name.size());
    if (bind(listenfd, (sockaddr *) &addr_server, len) < 0) {
        Close();
        return false;
    }
    return true;
}

bool SocketServer::Listen() {
    if (listen(listenfd, BACKLOG) < 0) {
        Close();
        return false;
    }
    return true;
}

bool SocketServer::Accept() {
    if ((acceptfd = accept4(listenfd, nullptr, nullptr, SOCK_CLOEXEC)) < 0) {
        Close();
        return false;
    }
    return true;
}

bool SocketServer::Authenticate() {
    // First framed message on the connection must be the shared token that the
    // app generated for this launch. Without it any process on the device
    // could drive the daemon.
    if (authToken.empty() || authToken.size() > TOKEN_LEN_MAX) return false;

    struct timeval tv;
    tv.tv_sec = 5;
    tv.tv_usec = 0;
    setsockopt(acceptfd, SOL_SOCKET, SO_RCVTIMEO, &tv, sizeof(tv));

    uint32_t netlen = 0;
    size_t got = 0;
    while (got < sizeof(netlen)) {
        ssize_t r = read(acceptfd, ((char*)&netlen) + got, sizeof(netlen) - got);
        if (r <= 0) return false;
        got += (size_t)r;
    }

    uint32_t len = ntohl(netlen);
    if (len == 0 || len > TOKEN_LEN_MAX) return false;

    char buf[TOKEN_LEN_MAX + 1];
    memset(buf, 0, sizeof(buf));
    got = 0;
    while (got < len) {
        ssize_t r = read(acceptfd, buf + got, len - got);
        if (r <= 0) return false;
        got += (size_t)r;
    }

    tv.tv_sec = 0;
    tv.tv_usec = 0;
    setsockopt(acceptfd, SOL_SOCKET, SO_RCVTIMEO, &tv, sizeof(tv));

    if (got != authToken.size()) return false;
    unsigned char diff = 0;
    for (size_t i = 0; i < got; i++) {
        diff |= (unsigned char)(buf[i] ^ authToken[i]);
    }
    return diff == 0;
}

int SocketServer::sendData(void *inData, size_t size) {
    char *buffer = (char *) inData;
    int numSent = 0;

    while (size) {
        do {
            numSent = write(acceptfd, buffer, size);
        } while (numSent == -1 && EINTR == errno);

        if (numSent <= 0) {
            Close();
            break;
        }

        size -= numSent;
        buffer += numSent;
    }
    return numSent;
}

bool SocketServer::send(void* inData, size_t size) {
    uint32_t length = htonl(size);
    if(sendData(&length, sizeof(uint32_t)) <= 0){
        return false;
    }
    return sendData((void*)inData, size) > 0;
}

int SocketServer::recvData(void *outData, size_t size) {
    char *buffer = (char *) outData;
    int numReceived = 0;

    while (size) {
        do {
            numReceived = read(acceptfd, buffer, size);
        } while (numReceived == -1 && EINTR == errno);

        if (numReceived <= 0) {
            Close();
            break;
        }

        size -= numReceived;
        buffer += numReceived;
    }
    return numReceived;
}

size_t SocketServer::receive(void* outData) {
    uint32_t length = 0;
    int code = recvData(&length, sizeof(uint32_t));
    if(code > 0){
        length = ntohl(length);
        if (length > PacketSize * 64) {
            return 0;
        }
        recvData(outData, static_cast<size_t>(length));
    }
    return length;
}

void SocketServer::Close() {
    if (acceptfd > 0) {
        close(acceptfd);
        acceptfd = -1;
    }
    if (listenfd > 0) {
        close(listenfd);
        listenfd = -1;
    }
}