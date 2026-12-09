#ifndef TCP_SOCKET_CLIENT_H
#define TCP_SOCKET_CLIENT_H
#include "Const.h"
#include <string>

class SocketClient {
public:
    int sockfd;
    sockaddr_un addr_server;
    char socket_name[108]; // 108 sun_path length max
    bool created,connected;

    SocketClient();

    bool Create();
    bool Connect(const std::string& name);
    bool SendAuth(const std::string& token);
    void Close();

    int sendData(void *inData, size_t size);
    bool send(void* inData, size_t size);

    int recvData(void *outData, size_t size);
    size_t receive(void* outData);
};

#endif