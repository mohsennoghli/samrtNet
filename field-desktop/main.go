// برنامه دسکتاپ میدانی نگهدار سلامت (بیمارستان صحرایی):
// یک فایل exe ویندوز بدون نصب و بدون شبکه. با اجرا، رابط فارسی حالت
// میدانی در مرورگر پیش‌فرض باز می‌شود؛ بسته میدانی و رویدادهای ثبت‌شده
// در فایل negahdar-field-data.json کنار خود exe نگه داشته می‌شوند و
// اکسل نتیجه عملیات میدانی هم کنار exe ذخیره و دانلود می‌شود.
package main

import (
	_ "embed"
	"encoding/base64"
	"encoding/json"
	"fmt"
	"io"
	"net"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
)

//go:embed web/index.html
var indexHTML []byte

//go:embed web/xlsx.full.min.js
var xlsxJS []byte

//go:embed web/Vazirmatn-Regular.ttf
var fontRegular []byte

//go:embed web/Vazirmatn-Bold.ttf
var fontBold []byte

func exeDir() string {
	exe, err := os.Executable()
	if err != nil {
		cwd, _ := os.Getwd()
		return cwd
	}
	return filepath.Dir(exe)
}

func dataFilePath() string {
	return filepath.Join(exeDir(), "negahdar-field-data.json")
}

func main() {
	mux := http.NewServeMux()
	mux.HandleFunc("/", func(w http.ResponseWriter, r *http.Request) {
		if r.URL.Path != "/" {
			http.NotFound(w, r)
			return
		}
		w.Header().Set("Content-Type", "text/html; charset=utf-8")
		_, _ = w.Write(indexHTML)
	})
	mux.HandleFunc("/xlsx.full.min.js", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "application/javascript; charset=utf-8")
		_, _ = w.Write(xlsxJS)
	})
	mux.HandleFunc("/Vazirmatn-Regular.ttf", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "font/ttf")
		_, _ = w.Write(fontRegular)
	})
	mux.HandleFunc("/Vazirmatn-Bold.ttf", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "font/ttf")
		_, _ = w.Write(fontBold)
	})

	// وضعیت میدانی (بسته + رویدادها) در فایل کنار exe.
	mux.HandleFunc("/api/state", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "application/json; charset=utf-8")
		switch r.Method {
		case http.MethodGet:
			data, err := os.ReadFile(dataFilePath())
			if err != nil {
				_, _ = w.Write([]byte("null"))
				return
			}
			_, _ = w.Write(data)
		case http.MethodPost:
			body, err := io.ReadAll(io.LimitReader(r.Body, 64<<20))
			if err != nil || !json.Valid(body) {
				http.Error(w, "invalid state", http.StatusBadRequest)
				return
			}
			if err := os.WriteFile(dataFilePath(), body, 0o644); err != nil {
				http.Error(w, err.Error(), http.StatusInternalServerError)
				return
			}
			_, _ = w.Write([]byte(`{"ok":true}`))
		case http.MethodDelete:
			_ = os.Remove(dataFilePath())
			_, _ = w.Write([]byte(`{"ok":true}`))
		default:
			http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
		}
	})

	// ذخیره اکسل نتیجه کنار exe (علاوه بر دانلود مرورگر).
	mux.HandleFunc("/api/result-file", func(w http.ResponseWriter, r *http.Request) {
		if r.Method != http.MethodPost {
			http.Error(w, "method not allowed", http.StatusMethodNotAllowed)
			return
		}
		var req struct {
			FileName string `json:"fileName"`
			Base64   string `json:"base64"`
		}
		if err := json.NewDecoder(io.LimitReader(r.Body, 64<<20)).Decode(&req); err != nil {
			http.Error(w, "invalid request", http.StatusBadRequest)
			return
		}
		name := filepath.Base(strings.TrimSpace(req.FileName))
		if name == "" || name == "." || !strings.HasSuffix(strings.ToLower(name), ".xlsx") {
			name = "field-result.xlsx"
		}
		data, err := base64.StdEncoding.DecodeString(req.Base64)
		if err != nil {
			http.Error(w, "invalid base64", http.StatusBadRequest)
			return
		}
		target := filepath.Join(exeDir(), name)
		if err := os.WriteFile(target, data, 0o644); err != nil {
			http.Error(w, err.Error(), http.StatusInternalServerError)
			return
		}
		w.Header().Set("Content-Type", "application/json; charset=utf-8")
		_ = json.NewEncoder(w).Encode(map[string]string{"ok": "true", "path": target})
	})

	listener, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		fmt.Println("Cannot start local server:", err)
		waitEnter()
		return
	}
	url := "http://" + listener.Addr().String() + "/"
	fmt.Println("Negahdar Salamat - Field Mode (offline)")
	fmt.Println("Open in browser:", url)
	fmt.Println("Data file:", dataFilePath())
	fmt.Println("Keep this window open while working. Close it to exit.")
	openBrowser(url)
	_ = http.Serve(listener, mux)
}

func openBrowser(url string) {
	var cmd *exec.Cmd
	switch runtime.GOOS {
	case "windows":
		cmd = exec.Command("rundll32", "url.dll,FileProtocolHandler", url)
	case "darwin":
		cmd = exec.Command("open", url)
	default:
		cmd = exec.Command("xdg-open", url)
	}
	_ = cmd.Start()
}

func waitEnter() {
	fmt.Println("Press Enter to exit...")
	_, _ = fmt.Scanln()
}
