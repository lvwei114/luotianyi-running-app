const {chromium}=require('playwright');
const {pathToFileURL}=require('url');
const path=require('path'),fs=require('fs');

(async()=>{
  const root=path.resolve(__dirname,'../..');
  const outputDir=path.join(root,'app','build','qa','offline-preview');
  const target=path.join(outputDir,'界面预览.html');
  const stamp=new Intl.DateTimeFormat('sv-SE',{timeZone:'Asia/Shanghai',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date()).replaceAll('-','');
  const executablePath=process.env.PREVIEW_BROWSER_EXECUTABLE;
  const browser=await chromium.launch(executablePath ? {executablePath,headless:true} : {headless:true});
  try {
    const context=await browser.newContext({offline:true,viewport:{width:1280,height:1000},locale:'zh-CN'});
    const page=await context.newPage();
    const errors=[],external=[];
    page.on('pageerror',e=>errors.push(e.message));
    page.on('request',r=>{if(/^https?:/.test(r.url()))external.push(r.url())});
    await page.goto(pathToFileURL(target).href,{waitUntil:'load'});
    const info=await page.evaluate(async()=>{
      const s=JSON.parse(document.getElementById('screens-data').textContent);
      await Promise.all(s.map(item=>new Promise((resolve,reject)=>{const im=new Image();im.onload=resolve;im.onerror=()=>reject(new Error(item.title));im.src=item.image})));
      return {screens:s.length,categories:[...new Set(s.map(item=>item.group))],allImagesEmbedded:s.every(item=>item.image.startsWith('data:image/png;base64,'))};
    });
    await page.locator('#next').click();
    if(await page.locator('#title').textContent()!=='天依跟你跑')throw Error('Next navigation failed');
    await page.getByRole('button',{name:'设置',exact:true}).click();
    await page.locator('#search').fill('背景');
    if(await page.locator('#screenlist button').count()!==2)throw Error('Search/filter failed');
    await page.locator('#zoom').click();
    if(!await page.locator('#lightbox').evaluate(e=>e.open))throw Error('Zoom failed');
    await page.locator('#close').click();
    await page.locator('#search').fill('');
    await page.getByRole('button',{name:'全部',exact:true}).click();
    await page.locator('#mode').click();
    if(await page.locator('#grid .card').count()!==info.screens)throw Error('Overview missing screens');
    await page.locator('#mode').click();
    await page.screenshot({path:path.join(outputDir,`offline-preview-desktop-${stamp}.png`)});
    await page.setViewportSize({width:390,height:844});
    if(await page.evaluate(()=>document.documentElement.scrollWidth>window.innerWidth))throw Error('Mobile overflow');
    await page.screenshot({path:path.join(outputDir,`offline-preview-mobile-${stamp}.png`)});
    if(errors.length||external.length)throw Error(JSON.stringify({errors,external}));
    const result={...info,offlineLocalFile:true,externalRequests:external,scriptErrors:errors,interactionChecks:['category','search','next','zoom','overview'],mobileWidth:390};
    fs.writeFileSync(path.join(outputDir,`offline-preview-validation-${stamp}.json`),JSON.stringify(result,null,2));
    console.log(JSON.stringify(result));
  } finally {await browser.close()}
})().catch(e=>{console.error(e);process.exit(1)});
