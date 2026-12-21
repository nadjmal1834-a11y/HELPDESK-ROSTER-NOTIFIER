// Drives the app's page inside its WebView on the emulator (debug builds allow this).
const { _android: android } = require('./node_modules/playwright');
const fs = require('fs');
const { execSync } = require('child_process');
const out = [];
const log = (k, v) => { const line = `${k}: ${typeof v === 'string' ? v : JSON.stringify(v)}`; console.log(line); out.push(line); };
const shot = name => fs.writeFileSync(`out/${name}.png`, execSync('adb exec-out screencap -p'));
const logcat = () => execSync('adb logcat -d -s HelpdeskRoster:V').toString();
const sleep = ms => new Promise(r => setTimeout(r, ms));
(async () => {
  try {
    const [device] = await android.devices();
    const webview = await device.webView({ pkg: 'mu.myt.helpdeskroster' });
    const page = await webview.page();
    // pick the first sample person so alarms get scheduled for them
    await page.evaluate(() => localStorage.setItem('helpdesk-me', 'Alex'));
    await page.reload(); await sleep(4000);
    log('voice switch', await page.inputValue('#voice'));
    log('voice status', await page.textContent('#voice-status'));
    log('native voice on', await page.evaluate(() => window.Android.voiceOn()));
    log('tts status', await page.evaluate(() => window.Android.ttsStatus()));
    await page.evaluate(() => document.getElementById('voice-box').scrollIntoView());
    shot('screen-voice');
    await page.click('#voice-test');
    await sleep(4000); shot('screen-during-test');
    await sleep(14000);
    shot('screen-after-test');
    let lc = logcat();
    log('test speech started', /reading reminder aloud/.test(lc));
    log('test speech finished', /reminder read aloud/.test(lc));
    log('speech problems', lc.split('\n').filter(l => /could not start|speech failed|cut off|stopped after|not allowed|no English/.test(l)));
    // a real alarm, 20 s from now, with the app sent to the background
    await page.evaluate(() => window.Android.schedule(JSON.stringify([{ at: Date.now() + 20000, title: 'Shift in 60 min', text: 'Test alarm', alarm: true, say: 'Attention Alex. Your shift starts in 1 hour, at 10:30. It runs until 18:00.' }])));
    execSync('adb logcat -c'); execSync('adb shell input keyevent KEYCODE_HOME');
    await sleep(40000);
    lc = logcat();
    log('background alarm speech started', /reading reminder aloud/.test(lc));
    log('background alarm speech finished', /reminder read aloud/.test(lc));
    log('background alarm problems', lc.split('\n').filter(l => /could not start|speech failed|cut off|stopped after|not allowed|no English/.test(l)));
    execSync('adb shell am start -n mu.myt.helpdeskroster/.MainActivity'); await sleep(3000);
    try { await page.evaluate(() => { lastSync = ''; syncNative(); }); } catch (e) { log('restore alarms', 'page reloaded, alarms reset on next open'); }
    await page.selectOption('#voice', '0'); await sleep(1500);
    log('native voice on after switching off', await page.evaluate(() => window.Android.voiceOn()));
    log('status when off', await page.textContent('#voice-status'));
    await page.selectOption('#voice', '1'); await sleep(1500);
    log('native voice on after switching back', await page.evaluate(() => window.Android.voiceOn()));
  } catch (e) {
    log('ERROR', String(e && e.stack || e));
    process.exitCode = 1;
  } finally {
    fs.writeFileSync('out/results.txt', out.join('\n') + '\n');
    process.exit();
  }
})();
