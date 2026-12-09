#include "client.h"
#include <stddef.h>

SocketClient::SocketClient(){
    created = false;
    connected = false;
    sockfd = -1;
}

bool SocketClient::Create() {
    created = (sockfd = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0)) != -1;
    return created;
}

bool SocketClient::Connect(const std::string& name) {
    if (name.empty() || name.size() >= SOCKET_NAME_MAX) return false;

    memset(socket_name, 0, sizeof(socket_name));
    socket_name[0] = '\0';
    memcpy(&socket_name[1], name.c_str(), name.size());

    memset(&addr_server, 0, sizeof(struct sockaddr_un));
    addr_server.sun_family = AF_UNIX; // Unix Domain instead of AF_INET IP domain
    memcpy(addr_server.sun_path, socket_name, 1 + name.size()); // 108 char max

    socklen_t len = (socklen_t)(offsetof(sockaddr_un, sun_path) + 1 + name.size());
    if (connect(sockfd, (sockaddr *) &addr_server, len) == -1) {
        Close();
        return false;
    }

    connected = true;
    return true;
}

bool SocketClient::SendAuth(const std::string& token) {
    if (!connected || token.empty() || token.size() > TOKEN_LEN_MAX) return false;
    return send((void*)token.data(), token.size());
}

int SocketClient::sendData(void *inData, size_t size) {
    char *buffer = (char *) inData;
    int numSent = 0;

    while (size) {
        do {
            numSent = write(sockfd, buffer, size);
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

bool SocketClient::send(void *inData, size_t size) {
    uint32_t length = htonl(size);
    if(sendData(&length, sizeof(uint32_t)) <= 0){
        return false;
    }
    return sendData((void*)inData, size) > 0;
}

int SocketClient::recvData(void *outData, size_t size) {
    char *buffer = (char *) outData;
    int numReceived = 0;

    while (size) {
        do {
            numReceived = read(sockfd, buffer, size);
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

size_t SocketClient::receive(void *outData) {
    uint32_t length = 0;
    int code = recvData(&length, sizeof(uint32_t));
    if(code > 0){
        length = ntohl(length);
        if (length > PacketSize * 1024) {
            return 0;
        }
        recvData(outData, static_cast<size_t>(length));
    }
    return length;
}

void SocketClient::Close() {
    connected = false;
    if (sockfd > 0) {
        close(sockfd);
        sockfd = -1;
    }
}