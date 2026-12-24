#!/usr/bin/env python3
"""Exercise account navigation on the disposable Android CI emulator (no credentials)."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = 'git.artdeell.mjlaunch.debug'

def adb(*args):
    return subprocess.check_output(['adb', *args], text=True, timeout=40)

def tree():
    adb('shell', 'uiautomator', 'dump', '/sdcard/orbit-window.xml')
    return ET.fromstring(adb('exec-out', 'cat', '/sdcard/orbit-window.xml'))

def node(root, name):
    return next((n for n in root.iter() if n.get('resource-id') == f'{PKG}:id/{name}'), None)

def tap(n):
    coords = [int(x) for x in re.findall(r'\d+', n.get('bounds', ''))]
    if len(coords) != 4 or coords[2] <= coords[0] or coords[3] <= coords[1]:
        raise RuntimeError(f'Invalid button bounds: {n.attrib}')
    adb('shell', 'input', 'tap', str((coords[0]+coords[2])//2), str((coords[1]+coords[3])//2))

def find(name, *, scroll=False):
    for attempt in range(10):
        root = tree()
        # Emulator home occasionally ANRs under CI load after an orientation
        # change. Dismiss only that unrelated system dialog, never our app's.
        if any(n.get('text') == "Pixel Launcher isn't responding" for n in root.iter()):
            close = next((n for n in root.iter() if n.get('resource-id') == 'android:id/aerr_close'), None)
            if close is not None:
                tap(close)
                time.sleep(1)
                continue
        if any(n.get('text') == "Process system isn't responding" for n in root.iter()):
            wait = next((n for n in root.iter() if n.get('resource-id') == 'android:id/aerr_wait'), None)
            if wait is not None:
                tap(wait)
                time.sleep(3)
                continue
        item = node(root, name)
        if item is not None:
            bounds = [int(x) for x in re.findall(r'\d+', item.get('bounds', ''))]
            if len(bounds) == 4 and bounds[2] > bounds[0] and bounds[3] > bounds[1]:
                return item
        if scroll:
            # wm size is in the display's natural orientation; hierarchy bounds
            # are in the current (landscape) coordinates actually used by input.
            screen = next((n for n in root.iter() if n.get('bounds')), None)
            coords = [int(x) for x in re.findall(r'\d+', screen.get('bounds', ''))] if screen is not None else []
            if len(coords) == 4:
                w, h = coords[2], coords[3]
                adb('shell', 'input', 'swipe', str(w*3//4), str(h*8//10), str(w*3//4), str(h*3//10), '300')
        time.sleep(1)
    raise RuntimeError(f'Account UI element not found: {name}')

def find_text(text):
    # Preference lists retain their scroll position when revisited. Start at the
    # top so a second toggle can be found even after the list was scrolled down.
    root = tree()
    scroller = node(root, 'recycler_view')
    bounds = [int(x) for x in re.findall(r'\d+', scroller.get('bounds', ''))] if scroller is not None else []
    if len(bounds) == 4 and bounds[3] > bounds[1]:
        x = (bounds[0] + bounds[2]) // 2
        for _ in range(4):
            adb('shell', 'input', 'swipe', str(x), str(bounds[1] + 10), str(x), str(bounds[3] - 10), '300')
    for attempt in range(10):
        root = tree()
        for item in root.iter():
            if item.get('text') == text:
                bounds = [int(x) for x in re.findall(r'\d+', item.get('bounds', ''))]
                if len(bounds) == 4 and bounds[2] > bounds[0] and bounds[3] > bounds[1]:
                    return item
        screen = next((n for n in root.iter() if n.get('bounds')), None)
        bounds = [int(x) for x in re.findall(r'\d+', screen.get('bounds', ''))] if screen is not None else []
        if len(bounds) == 4:
            w, h = bounds[2], bounds[3]
            adb('shell', 'input', 'swipe', str(w*3//4), str(h*8//10), str(w*3//4), str(h*3//10), '300')
        time.sleep(1)
    raise RuntimeError(f'UI text not found: {text}')

def main():
    root = tree()
    if node(root, 'button_microsoft_authentication') is None:
        tap(find('account_item'))
    find('button_microsoft_authentication')
    find('button_elyby_authentication')
    tap(find('button_local_authentication', scroll=True))
    find('login_edit_email')
    find('login_button', scroll=True)
    tap(find('login_back', scroll=True))
    find('button_microsoft_authentication')
    tap(find('account_back'))
    find('christmas_greeting')
    tap(find('settings_button'))
    tap(find_text('Christmas decorations'))
    tap(find('setting_button'))
    find('play_button')
    if node(tree(), 'christmas_greeting') is not None:
        raise RuntimeError('Christmas greeting remained visible after disabling decorations')
    tap(find('settings_button'))
    tap(find_text('Christmas decorations'))
    tap(find('setting_button'))
    find('christmas_greeting')
    print('Account navigation and Christmas toggle passed; online login not exercised.')

if __name__ == '__main__':
    try:
        main()
    except Exception as exc:
        detail = str(exc)
        try:
            current = tree()
            elements = [(n.get('resource-id'), n.get('text'), n.get('bounds')) for n in current.iter()
                        if n.get('resource-id') or n.get('text')]
            detail += ' | visible UI: ' + repr(elements[:60])
        except Exception as dump_error:
            detail += ' | UI dump failed: ' + str(dump_error)
        print('::error title=Account navigation::' + detail.replace('%', '%25').replace('\n', '%0A').replace('\r', '%0D'), flush=True)
        raise
