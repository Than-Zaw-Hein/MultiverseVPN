package main

// #include <stdint.h>
import "C"

import (
	"context"
	"io"
	"net"
	"os"
	"sync"
	"time"

	"golang.getoutline.org/sdk/network"
	"golang.getoutline.org/sdk/network/lwip2transport"
	"golang.getoutline.org/sdk/network/packetrelay"
	"golang.getoutline.org/sdk/transport"
	"golang.getoutline.org/sdk/transport/shadowsocks"
	"golang.org/x/sys/unix"
)

type session struct {
	cancel context.CancelFunc
	tun    *os.File
	device network.IPDevice
	pumps  sync.WaitGroup
}

var lifecycle sync.Mutex
var active *session

// Every caller holds lifecycle. Closing the pollable TUN and the IP device wakes
// both pumps before the singleton lwIP stack is reused for another connection.
func closeActive() {
	if active == nil {
		return
	}
	active.cancel()
	if active.tun != nil {
		active.tun.Close()
	}
	if active.device != nil {
		active.device.Close()
	}
	active.pumps.Wait()
	active = nil
}

//export validateOutline
func validateOutline(data *C.char, size C.int) C.int {
	_, err := parseKey(C.GoStringN(data, size))
	if err != nil {
		return 1
	}
	return 0
}

//export startOutline
func startOutline(data *C.char, size C.int, fd C.int) C.int {
	key, err := parseKey(C.GoStringN(data, size))
	if err != nil {
		return 1
	}
	d := net.Dialer{Timeout: 10 * time.Second}
	tcp, err := shadowsocks.NewStreamDialer(&transport.TCPEndpoint{Address: key.address, Dialer: d}, key.crypto)
	if err != nil {
		return 1
	}
	if len(key.prefix) > 0 {
		tcp.SaltGenerator = shadowsocks.NewPrefixSaltGenerator(key.prefix)
	}
	udp, err := shadowsocks.NewPacketListener(&transport.UDPEndpoint{Address: key.address, Dialer: d}, key.crypto)
	if err != nil {
		return 1
	}
	relay, err := packetrelay.NewPacketRelayFromPacketListener(udp, 60*time.Second)
	if err != nil {
		return 3
	}

	ctx, cancel := context.WithCancel(context.Background())
	s := &session{cancel: cancel}
	lifecycle.Lock()
	closeActive()
	active = s
	lifecycle.Unlock()

	ready := checkProxy(ctx, tcp)
	lifecycle.Lock()
	defer lifecycle.Unlock()
	if active != s {
		return 3
	}
	if !ready {
		closeActive()
		return 2
	}
	copyFD, err := unix.FcntlInt(uintptr(fd), unix.F_DUPFD_CLOEXEC, 0)
	if err != nil {
		closeActive()
		return 3
	}
	// Go's network poller can interrupt a blocked read when this file closes.
	if err = unix.SetNonblock(copyFD, true); err != nil {
		unix.Close(copyFD)
		closeActive()
		return 3
	}
	s.tun = os.NewFile(uintptr(copyFD), "android-vpn-tun")
	s.device, err = lwip2transport.ConfigureDeviceWithRelay(tcp, relay)
	if err != nil {
		closeActive()
		return 3
	}
	s.pumps.Add(2)
	go s.copyPackets(s.device, s.tun)
	go s.copyPackets(s.tun, s.device)
	return 0
}

func (s *session) copyPackets(dst io.Writer, src io.Reader) {
	io.Copy(dst, src)
	s.pumps.Done()
	lifecycle.Lock()
	if active == s {
		closeActive()
	}
	lifecycle.Unlock()
}

//export stopOutline
func stopOutline() {
	lifecycle.Lock()
	defer lifecycle.Unlock()
	closeActive()
}

//export outlineRunning
func outlineRunning() C.int {
	lifecycle.Lock()
	defer lifecycle.Unlock()
	if active != nil && active.device != nil {
		return 1
	}
	return 0
}

func main() {}
