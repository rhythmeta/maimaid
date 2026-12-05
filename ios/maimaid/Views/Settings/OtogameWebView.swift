import SwiftUI
import WebKit

struct OtogameWebView: UIViewRepresentable {
    /// Bumped by the parent to reload the page. Reloading in place keeps the same
    /// `WKWebView` (and its WebKit processes) instead of rebuilding the subtree.
    var reloadToken: Int = 0
    let onAuthorizationHeader: @MainActor (String) -> Void

    private static let startURL = URL(string: "https://u.otogame.net/maimai/music")

    func makeCoordinator() -> Coordinator {
        Coordinator(reloadToken: reloadToken, onAuthorizationHeader: onAuthorizationHeader)
    }

    func makeUIView(context: Context) -> WKWebView {
        let contentController = WKUserContentController()
        contentController.addUserScript(
            WKUserScript(
                source: Self.authorizationCaptureScript,
                injectionTime: .atDocumentStart,
                forMainFrameOnly: true,
                in: .page
            )
        )
        contentController.add(
            context.coordinator,
            contentWorld: .page,
            name: Self.messageHandlerName
        )

        let configuration = WKWebViewConfiguration()
        configuration.userContentController = contentController
        configuration.websiteDataStore = .default()

        let webView = WKWebView(frame: .zero, configuration: configuration)
        webView.allowsBackForwardNavigationGestures = true
        // The page sits below a native header inside a SwiftUI stack. Leaving the
        // scroll view in charge of safe-area insets makes UIKit re-apply insets on
        // every web layout pass, which feeds straight back into the hosting view's
        // layout (and was showing up in main-thread hang reports).
        webView.scrollView.contentInsetAdjustmentBehavior = .never
        if let url = Self.startURL {
            webView.load(URLRequest(url: url))
        }
        return webView
    }

    func updateUIView(_ webView: WKWebView, context: Context) {
        guard context.coordinator.reloadToken != reloadToken else { return }
        context.coordinator.reloadToken = reloadToken
        guard let url = Self.startURL else { return }
        webView.load(URLRequest(url: url))
    }

    static func dismantleUIView(_ webView: WKWebView, coordinator: Coordinator) {
        // Tear the page down completely: a live page keeps scheduling layout and
        // JS work in this process after the view is gone.
        webView.stopLoading()
        webView.navigationDelegate = nil
        webView.uiDelegate = nil
        webView.configuration.userContentController.removeScriptMessageHandler(
            forName: messageHandlerName,
            contentWorld: .page
        )
        webView.loadHTMLString("", baseURL: nil)
    }

    @MainActor
    final class Coordinator: NSObject, WKScriptMessageHandler {
        var reloadToken: Int
        private let onAuthorizationHeader: @MainActor (String) -> Void

        init(reloadToken: Int, onAuthorizationHeader: @escaping @MainActor (String) -> Void) {
            self.reloadToken = reloadToken
            self.onAuthorizationHeader = onAuthorizationHeader
        }

        func userContentController(
            _ userContentController: WKUserContentController,
            didReceive message: WKScriptMessage
        ) {
            guard message.name == OtogameWebView.messageHandlerName,
                  let value = message.body as? String else {
                return
            }
            onAuthorizationHeader(value)
        }
    }

    private static let messageHandlerName = "otogameAuthorization"

    private static let authorizationCaptureScript = #"""
    (() => {
      const sendAuthorization = (value) => {
        if (typeof value !== 'string') return;
        const header = value.trim();
        if (/^Bearer\s+\S+$/i.test(header)) {
          window.webkit.messageHandlers.otogameAuthorization.postMessage(header);
        }
      };

      const inspectCredential = (key, value) => {
        if (typeof value !== 'string') return;
        const credential = value.trim();
        if (/^Bearer\s+\S+$/i.test(credential)) {
          sendAuthorization(credential);
          return;
        }
        if (typeof key === 'string'
            && key.toUpperCase() === 'TOKEN'
            && /^v2\.local\.[A-Za-z0-9._~+\/=\-]+$/i.test(credential)) {
          sendAuthorization(`Bearer ${credential}`);
        }
      };

      const inspectHeaders = (headers) => {
        if (!headers) return;
        try {
          new Headers(headers).forEach((value, name) => {
            if (name.toLowerCase() === 'authorization') inspectCredential(name, value);
          });
        } catch (_) {}
      };

      const originalFetch = window.fetch;
      if (originalFetch) {
        window.fetch = function(input, init) {
          try {
            inspectHeaders(init && init.headers);
            if (input instanceof Request) inspectHeaders(input.headers);
          } catch (_) {}
          return originalFetch.apply(this, arguments);
        };
      }

      const originalSetRequestHeader = XMLHttpRequest.prototype.setRequestHeader;
      XMLHttpRequest.prototype.setRequestHeader = function(name, value) {
        if (typeof name === 'string' && name.toLowerCase() === 'authorization') {
          inspectCredential(name, value);
        }
        return originalSetRequestHeader.apply(this, arguments);
      };

      const originalStorageSetItem = Storage.prototype.setItem;
      Storage.prototype.setItem = function(key, value) {
        const result = originalStorageSetItem.apply(this, arguments);
        inspectCredential(key, value);
        return result;
      };

      const inspectStorage = (storage) => {
        try {
          for (let index = 0; index < storage.length; index += 1) {
            const key = storage.key(index);
            inspectCredential(key, storage.getItem(key));
          }
        } catch (_) {}
      };

      inspectStorage(window.localStorage);
      inspectStorage(window.sessionStorage);
      window.addEventListener('storage', () => {
        inspectStorage(window.localStorage);
        inspectStorage(window.sessionStorage);
      });
    })();
    """#
}
