// Run from the repository root with Node 22+.
import {readFileSync, readdirSync, existsSync} from "node:fs";
import assert from "node:assert/strict";

const root = "src/main/resources/";
const art = root + "assets/lastpulse/";
const data = root + "data/lastpulse/";
const json = file => JSON.parse(readFileSync(file, "utf8"));
const files = dir => readdirSync(dir, {recursive:true}).map(s=>s.replaceAll("\\","/"))
    .filter(s=>s.endsWith(".json"));
const en = json(art+"lang/en_us.json"), ru = json(art+"lang/ru_ru.json");
assert.deepEqual(Object.keys(en).sort(), Object.keys(ru).sort());
for (const key of Object.keys(en)) {
    assert(en[key].trim() && ru[key].trim(),key);
    const args = text => text.match(/%(?:\d+\$)?[sd]/g)?.length ?? 0;
    assert.equal(args(en[key]), args(ru[key]), key);
}
const sounds = json(art+"sounds.json");
for (const event of Object.values(sounds)) {
    assert(en[event.subtitle], event.subtitle);
    for(const entry of event.sounds) {
        const name = typeof entry==="string" ? entry : entry.name;
        assert(existsSync(art+"sounds/"+name.split(":")[1]+".ogg"),name);
    }
}
const all = files(root);
for(const file of all) json(root+file);
const models = files(art+"models/");
for (const path of models) {
    const model=json(art+"models/"+path);
    for (const texture of Object.values(model.textures??{}))
        if(texture.startsWith("lastpulse:"))
            assert(existsSync(art+"textures/"+texture.slice(10)+".png"),path+" "+texture);
}
const recipes = files(data+"recipe/");
const advancements = files(data+"advancement/");
for (const path of advancements) {
    const entry = json(data+"advancement/"+path);
    for (const recipe of entry.rewards?.recipes??[])
        if(recipe.startsWith("lastpulse:")) assert(recipes.includes(recipe.slice(10)+".json"),path);
    for (const label of [entry.display?.title,entry.display?.description])
        if(label?.translate) assert(en[label.translate],label.translate);
}
console.log({json:all.length,keys:Object.keys(en).length,sounds:Object.keys(sounds).length,
    models:models.length,recipes:recipes.length,advancements:advancements.length});
