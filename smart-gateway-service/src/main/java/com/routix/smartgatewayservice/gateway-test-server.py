// -================wrong file ============== actuall file in route
from http.server import BaseHTTPRequestHandler, HTTPServer

class GatewayTestHandler(BaseHTTPRequestHandler):

    def handle_request(self):
        content_length = int(self.headers.get("Content-Length", 0))
        body = self.rfile.read(content_length)

        print("\n========== INCOMING REQUEST ==========")
        print("Method:", self.command)
        print("Path:", self.path)
        print("Headers:")
        print(self.headers)
        print("Body:", body.decode("utf-8", errors="replace"))
        print("======================================\n")

        response = b'{"message":"Request received successfully"}'

        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("X-Target-Service", "Gateway-Test-Server")
        self.send_header("Content-Length", str(len(response)))
        self.end_headers()
        self.wfile.write(response)

    do_GET = handle_request
    do_POST = handle_request
    do_PUT = handle_request
    do_DELETE = handle_request

server = HTTPServer(("localhost", 9000), GatewayTestHandler)

print("Gateway test server running on port 9000...")
server.serve_forever()
