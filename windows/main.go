package main

import (
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
)

const liveUrl = "https://raghul-cp.github.io/vera/"

func findBrowserExe() string {
	candidates := []string{
		filepath.Join(os.Getenv("ProgramFiles(x86)"), "Microsoft", "Edge", "Application", "msedge.exe"),
		filepath.Join(os.Getenv("ProgramFiles"), "Microsoft", "Edge", "Application", "msedge.exe"),
		filepath.Join(os.Getenv("ProgramFiles"), "Google", "Chrome", "Application", "chrome.exe"),
		filepath.Join(os.Getenv("ProgramFiles(x86)"), "Google", "Chrome", "Application", "chrome.exe"),
		filepath.Join(os.Getenv("LocalAppData"), "Google", "Chrome", "Application", "chrome.exe"),
	}
	for _, p := range candidates {
		if p != "" && !strings.HasPrefix(p, string(os.PathSeparator)) {
			if _, err := os.Stat(p); err == nil {
				return p
			}
		} else if _, err := os.Stat(p); err == nil {
			return p
		}
	}
	return ""
}

func targetURL() string {
	exe, err := os.Executable()
	if err == nil {
		localHtml := filepath.Join(filepath.Dir(exe), "VeraSky-Standalone.html")
		if _, statErr := os.Stat(localHtml); statErr == nil {
			return "file:///" + filepath.ToSlash(localHtml)
		}
	}
	return liveUrl
}

func main() {
	target := targetURL()
	if runtime.GOOS == "windows" {
		if browser := findBrowserExe(); browser != "" {
			cmd := exec.Command(browser, "--app="+target, "--window-size=440,840")
			if err := cmd.Start(); err == nil {
				return
			}
		}
		_ = exec.Command("rundll32", "url.dll,FileProtocolHandler", target).Start()
		return
	}
	fmt.Println("Open Vera Sky at:", target)
}
