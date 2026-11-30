package main

import (
	"context"
	"crypto/rand"
	"encoding/binary"
	"errors"
	"io"
	"time"

	"golang.getoutline.org/sdk/transport"
	"golang.org/x/net/dns/dnsmessage"
)

// An authenticated reply from a destination proves the proxy can relay traffic.
// A TCP connection to the public server port alone cannot detect a wrong key.
func checkProxy(ctx context.Context, dialer transport.StreamDialer) bool {
	for _, resolver := range []string{"1.1.1.1:53", "8.8.8.8:53"} {
		attempt, cancel := context.WithTimeout(ctx, 4*time.Second)
		err := queryDNS(attempt, dialer, resolver)
		cancel()
		if err == nil {
			return true
		}
		if ctx.Err() != nil {
			break
		}
	}
	return false
}

func queryDNS(ctx context.Context, dialer transport.StreamDialer, resolver string) error {
	conn, err := dialer.DialStream(ctx, resolver)
	if err != nil {
		return err
	}
	defer conn.Close()
	stop := context.AfterFunc(ctx, func() { conn.Close() })
	defer stop()
	if deadline, ok := ctx.Deadline(); ok {
		conn.SetDeadline(deadline)
	}
	var length [2]byte
	if _, err := rand.Read(length[:]); err != nil {
		return err
	}
	id := binary.BigEndian.Uint16(length[:])
	query := dnsmessage.Message{
		Header: dnsmessage.Header{ID: id, RecursionDesired: true},
		Questions: []dnsmessage.Question{{
			Name: dnsmessage.MustNewName("example.com."), Type: dnsmessage.TypeA, Class: dnsmessage.ClassINET,
		}},
	}
	data, err := query.Pack()
	if err != nil {
		return err
	}
	binary.BigEndian.PutUint16(length[:], uint16(len(data)))
	if _, err := conn.Write(append(length[:], data...)); err != nil {
		return err
	}
	if _, err := io.ReadFull(conn, length[:]); err != nil {
		return err
	}
	response := make([]byte, int(binary.BigEndian.Uint16(length[:])))
	if _, err := io.ReadFull(conn, response); err != nil {
		return err
	}
	var reply dnsmessage.Message
	if err := reply.Unpack(response); err != nil || !reply.Response || reply.ID != id {
		return errors.New("invalid DNS reply")
	}
	return nil
}
