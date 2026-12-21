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
    await sleep(12000);
    shot('screen-after-test');
    const lc = logcat();
    log('test speech started', /reading reminder aloud/.test(lc));
    log('test speech finished', /reminder read aloud/.test(lc));
    log('speech problems', lc.split('\n').filter(l => /could not start|speech failed|cut off|no English/.test(l)));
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
