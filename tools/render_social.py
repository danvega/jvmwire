from pathlib import Path
from playwright.sync_api import sync_playwright
# Run with Python and Playwright Chromium installed. Commit the rendered PNGs with CSS changes.
template = Path(__file__).resolve().with_name("social.html")
base = template.parents[1] / "src/main/resources/static"
out=base/"social"
out.mkdir(exist_ok=True)

cards={
 'home':('spring','Java, Spring & AI news<br>in one live feed.','Releases,Security,Community'),
 'security':('security','Security Radar','CVEs,Patches,Advisories'),
 'jdk':('java','JDK Tracker','Java,LTS,Early builds'),
 'jeps':('java','JDK Enhancement<br>Proposals','Drafts,Targets,Changes'),
 'champions':('spring','Java Champions','People,Profiles,Articles'),
 'community':('ai','Community','DEV,Hacker News,Reddit'),
 'release':('release','Release Radar','Java,Spring,Frameworks'),
 'agents':('mcp','JVM news for AI agents','MCP,Tools,Resources'),
}
with sync_playwright() as p:
 b=p.chromium.launch(headless=True)
 page=b.new_page(viewport={'width':1200,'height':630},device_scale_factor=1)
 page.goto(template.as_uri())
 for i,(slug,(topic,label,tags)) in enumerate(cards.items()):
  bounds=page.evaluate("""async ([topic,label,tags,i])=>{
    document.querySelector('p').innerHTML=label;
    document.querySelector('p').style.fontSize=i?'48px':'42px';
    document.querySelectorAll('b').forEach((el,j)=>el.textContent=tags.split(',')[j]);
    const art=document.querySelector('img');art.src='wire.svg#'+topic;await art.decode();
    await document.fonts.ready;
    return [document.querySelector('section').getBoundingClientRect().bottom,art.naturalWidth]
  }""",[topic,label,tags,i])
  print(slug,bounds)
  page.screenshot(path=out/(slug+'-v1.png'))
 b.close()
