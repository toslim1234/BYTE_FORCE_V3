//
// Created by matadoryuki on 13/06/2024.
//

#ifndef INJECTOR_LITE_FREEFIRE_BASE_CONST_H
#define INJECTOR_LITE_FREEFIRE_BASE_CONST_H


#include <stdlib.h>
#include <unistd.h>
#include <sys/types.h>
#include <sys/socket.h>
#include <netinet/in.h>
#include <arpa/inet.h>
#include <netdb.h>
#include <string>
#include <vector>
#include <errno.h>
#include <stdio.h>
#include <sys/un.h>

// Socket name is generated at runtime by the app (see Initialize.java) and
// handed to the daemon through the BKL_SOCK environment variable. Keeping a
// constant here leaks a stable fingerprint in /proc/net/unix.
#define SOCKET_NAME_MAX 100
#define TOKEN_LEN_MAX 64
#define BACKLOG 8
#define PacketSize 4096



#endif //INJECTOR_LITE_FREEFIRE_BASE_CONST_H
