"""Hand tracking: open palm runs, fist jumps, thumbs up stops."""
import os, socket, urllib.request
import cv2
import mediapipe as mp
from mediapipe.tasks.python import BaseOptions, vision

URL = ("https://storage.googleapis.com/mediapipe-models/gesture_recognizer/"
       "gesture_recognizer/float16/latest/gesture_recognizer.task")
MODEL = os.path.join(os.path.dirname(os.path.abspath(__file__)), "gesture_recognizer.task")
GESTURES = {"Open_Palm": "RIGHT", "Closed_Fist": "RIGHT JUMP", "Thumb_Up": "STOP"}

def load_model():
    if not os.path.exists(MODEL):
        print("Downloading the hand model (about 8 MB, first time only)...", flush=True)
        urllib.request.urlretrieve(URL, MODEL + ".part")
        os.replace(MODEL + ".part", MODEL)
    with open(MODEL, "rb") as f:
        return f.read()

def main():
    recognizer = vision.GestureRecognizer.create_from_options(vision.GestureRecognizerOptions(
        base_options=BaseOptions(model_asset_buffer=load_model()), num_hands=1))
    cam = cv2.VideoCapture(0)
    if not cam.isOpened():
        raise SystemExit("Camera not found. Close other apps that are using it.")
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    message = "NONE"
    while True:
        ok, frame = cam.read()
        if not ok:
            break
        frame = cv2.flip(frame, 1)
        rgb = cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)
        result = recognizer.recognize(mp.Image(image_format=mp.ImageFormat.SRGB, data=rgb))
        if not result.hand_landmarks:
            message = "NONE"
        else:
            name = result.gestures[0][0].category_name
            message = GESTURES.get(name, message)  # unclear shape: keep the last one
            h, w = frame.shape[:2]
            for point in result.hand_landmarks[0]:
                cv2.circle(frame, (int(point.x * w), int(point.y * h)), 5, (0, 255, 0), -1)
        sock.sendto(message.encode(), ("127.0.0.1", 5005))
        small = cv2.resize(frame, (240, 180))
        ok, jpeg = cv2.imencode(".jpg", small, [cv2.IMWRITE_JPEG_QUALITY, 60])
        if ok:
            sock.sendto(jpeg.tobytes(), ("127.0.0.1", 5006))

if __name__ == "__main__":
    main()
