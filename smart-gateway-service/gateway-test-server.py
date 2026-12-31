from http.server import HTTPServer, BaseHTTPRequestHandler
import time
import json


class MockServerHandler(BaseHTTPRequestHandler):

    def do_GET(self):

        if self.path == "/v1/slow":
            print("Received slow request. Waiting 10 seconds...")

            time.sleep(10)

            response = {
                "message": "Slow response completed",
                "delaySeconds": 10
            }

            body = json.dumps(response).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

        else:
            print(f"Received fast request: {self.path}")

            response = {
                "message": "Fast response OK",
                "path": self.path
            }

            body = json.dumps(response).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)


server = HTTPServer(("127.0.0.1", 9000), MockServerHandler)

print("Mock server running on http://127.0.0.1:9000")

server.serve_forever()