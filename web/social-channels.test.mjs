import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';

const profiles = {
  "TikTok": "https://www.tiktok.com/@lg.digitalca",
  "Facebook": "https://www.facebook.com/LGDigitalCA/",
  "X": "https://x.com/LGDigitalCAD",
  "YouTube": "https://www.youtube.com/@LGDigitalApp",
  "Telegram": "https://t.me/LGDigitalCA"
};
const upcoming = ["Instagram", "Threads", "Reddit", "LinkedIn", "Discord", "Bluesky"];
const read = path => readFileSync(new URL(path, import.meta.url), 'utf8');
const version = createHash('sha256').update(read('social-channels.css')).digest('hex').slice(0, 16);

for (const file of ['index.html', 'links.html']) {
  test(file + ' has one static social section with the approved destinations and local logos', () => {
    const html = read(file);
    assert.ok(html.includes(`href="/social-channels.css?v=${version}"`));
    const sections = [...html.matchAll(/<section [^>]*class="lg-channels"[^>]*>([\s\S]*?)<\/section>/g)];
    assert.equal(sections.length, 1);
    const [active, pending] = sections[0][1].split(/<h3 [^>]+>Coming Soon<\/h3>/);
    assert.ok(pending);
    assert.doesNotMatch(pending, /<(?:a|button)\b|href=|tabindex|onclick/i);
    assert.deepEqual([...active.matchAll(/href="([^"]+)"/g)].map(m => m[1]), Object.values(profiles));
    assert.equal((active.match(/<a\b/g) || []).length, Object.keys(profiles).length);
    for (const [name, url] of Object.entries(profiles)) {
      const link = active.split('<li>').find(item => item.includes(`href="${url}"`));
      assert.match(link, /target="_blank" rel="noopener noreferrer"/);
      assert.ok(link.includes(`aria-label="${name},`));
      assert.ok(link.includes(`/assets/social/${name.toLowerCase()}.svg"`));
    }
    for (const [group, names] of [[active, Object.keys(profiles)], [pending, upcoming]]) {
      assert.deepEqual([...group.matchAll(/<img [^>]+>([^<\n]+)/g)].map(m => m[1]), names);
      for (const name of names) {
        const path = `assets/social/${name.toLowerCase()}.svg`;
        assert.ok(group.includes(`src="/${path}"`));
        assert.ok(read(path).includes(`<title>${name}</title>`));
      }
    }
  });
}
