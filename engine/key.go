package main

import (
	"encoding/base64"
	"errors"
	"net"
	"net/url"
	"strconv"
	"strings"
	"unicode/utf8"

	"golang.getoutline.org/sdk/transport/shadowsocks"
)

type accessKey struct {
	address string
	crypto  *shadowsocks.EncryptionKey
	prefix  []byte
}

var errKey = errors.New("invalid or unsupported static Outline key")

func decodeBase64(value string) (string, error) {
	for _, codec := range []*base64.Encoding{
		base64.RawURLEncoding, base64.URLEncoding, base64.RawStdEncoding, base64.StdEncoding,
	} {
		data, err := codec.DecodeString(value)
		if err == nil && utf8.Valid(data) {
			return string(data), nil
		}
	}
	return "", errKey
}

func parseKey(raw string) (accessKey, error) {
	var key accessKey
	raw = strings.TrimSpace(raw)
	if len(raw) > 8192 || !strings.HasPrefix(raw, "ss://") {
		return key, errKey
	}
	// The optional display label is not part of the connection parameters.
	raw, _, _ = strings.Cut(raw, "#")
	mainPart, query, _ := strings.Cut(strings.TrimPrefix(raw, "ss://"), "?")
	if !strings.Contains(mainPart, "@") {
		// Older keys encode the entire method:password@host:port payload.
		decoded, err := decodeBase64(strings.TrimSuffix(mainPart, "/"))
		if err != nil {
			return key, errKey
		}
		mainPart = decoded
	}
	u, err := url.Parse("ss://" + mainPart)
	if err != nil || u.User == nil || u.Hostname() == "" || (u.Path != "" && u.Path != "/") {
		return key, errKey
	}
	port, err := strconv.ParseUint(u.Port(), 10, 16)
	if err != nil || port == 0 || strings.ContainsAny(u.Hostname(), " \t\r\n%") {
		return key, errKey
	}
	method := u.User.Username()
	secret, plain := u.User.Password()
	if !plain {
		decoded, err := decodeBase64(method)
		if err != nil {
			return key, errKey
		}
		method, secret, _ = strings.Cut(decoded, ":")
	}
	if secret == "" {
		return key, errKey
	}
	key.crypto, err = shadowsocks.NewEncryptionKey(method, secret)
	if err != nil {
		return key, errKey
	}
	params, err := url.ParseQuery(query)
	if err != nil {
		return key, errKey
	}
	for name, values := range params {
		if (name != "outline" && name != "prefix") || len(values) != 1 {
			return key, errKey
		}
	}
	for _, r := range params.Get("prefix") {
		if r > 255 {
			return key, errKey
		}
		key.prefix = append(key.prefix, byte(r))
	}
	// Preserve at least 16 random bytes of salt for every connection.
	if len(key.prefix) > key.crypto.SaltSize()-16 {
		return key, errKey
	}
	key.address = net.JoinHostPort(u.Hostname(), strconv.FormatUint(port, 10))
	return key, nil
}
