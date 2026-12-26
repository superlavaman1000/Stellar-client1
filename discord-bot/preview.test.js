const test=require('node:test')
const assert=require('node:assert/strict')
const vm=require('node:vm')
const html=require('node:fs').readFileSync('Ticket preview.html','utf8')
const script=html.split('<script>')[1].split('</script>')[0]
class Element {
 constructor(){this.children=[]}
 append(...e){this.children.push(...e)}
 replaceChildren(){this.children=[]}
 showModal(){this.visible=true}
 close(){this.visible=false}
}
test('preview opens each form and changes to claim and closed states',()=>{
 for(let i=0;i<4;i++){
  const nodes={}
  const document={querySelector:k=>nodes[k]??=new Element(),createElement:()=>new Element()}
  vm.runInNewContext(script,{document,scrollTo(){}})
  const view=nodes['#view']
  view.children[2].children[i].onclick()
  assert.equal(nodes.dialog.visible,true)
  nodes['#fields'].children.forEach(l=>l.children[0].value='Test player')
  nodes.form.onsubmit({preventDefault(){}})
  const [intro,info,claim,close,prompt,menu,update]=view.children
  assert.match(intro.textContent,/Thank you/)
  menu.value='Other';menu.onchange()
  assert.ok(menu.disabled)
  claim.onclick()
  assert.match(update.textContent,/claimed/)
  close.onclick()
  assert.equal(close.textContent,'Reopen')
 }
})
