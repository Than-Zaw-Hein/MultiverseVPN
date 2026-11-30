package main

import (
	"encoding/base64"
	"testing"
)

func TestStaticKeys(t *testing.T) {
	user := "chacha20-ietf-poly1305:test:password"
	encode := base64.RawURLEncoding.EncodeToString
	for _, url := range []string{
		"ss://" + encode([]byte(user)) + "@192.0.2.8:4321/?outline=1#Singapore",
		"ss://" + encode([]byte(user+"@192.0.2.8:4321")),
		"ss://chacha20-ietf-poly1305:test%3Apassword@192.0.2.8:4321/",
	} {
		key, err := parseKey(url)
		if err != nil || key.address != "192.0.2.8:4321" {
			t.Fatalf("valid static key failed: %v", err)
		}
	}
	key, err := parseKey("ss://aes-256-gcm:pass@[2001:db8::1]:8443/?prefix=GET%20")
	if err != nil || string(key.prefix) != "GET " || key.address != "[2001:db8::1]:8443" {
		t.Fatal("IPv6 server address or prefix failed")
	}
}

func TestUnsupportedKeys(t *testing.T) {
	for _, input := range []string{
		"ssconf://example.org/config", "ss://invalid", "ss://aes-256-gcm:@example.org:3030",
		"ss://rc4:no@example.org:1234", "ss://aes-256-gcm:pw@example.org:65536",
		"ss://aes-256-gcm:pw@example.org", "ss://aes-256-gcm:pw@example.org:1/?plugin=x",
		"ss://aes-128-gcm:pw@example.org:1/?prefix=uses-entropy",
	} {
		if _, err := parseKey(input); err != errKey {
			t.Fatalf("malformed or unsupported key was accepted")
		}
	}
}
