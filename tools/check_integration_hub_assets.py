"""Offline manifest tests. These do not claim a Minecraft or addon runtime pass."""
from pathlib import Path
import json, hashlib
ROOT=Path(__file__).resolve().parents[1]
ROLES={
 'frame':([' I ','ICI',' I '],{'I':'minecraft:iron_ingot','C':'ae2lpt:loop_crystal'},4),
 'glass':(['IGI','GCG','IGI'],{'I':'minecraft:iron_ingot','G':'minecraft:glass','C':'ae2lpt:loop_crystal'},6),
 'placeholder':(['IFI','F F','IFI'],{'I':'minecraft:iron_ingot','F':'ae2lpt:loop_crystal_fragment'},1)
}
def check(v):
    g=ROOT/'versions'/('neoforge-'+v)/'src/main/resources'
    def load(f):return json.loads((g/f).read_text(encoding='utf-8-sig'))
    tags=load('data/minecraft/tags/block/mineable/pickaxe.json')['values']
    r={}
    for role,(pattern,keys,count) in ROLES.items():
        path='loop_integration_hub_'+role; rid='ae2lpt:'+path
        recipe=load('data/ae2lpt/recipe/'+path+'.json')
        assert recipe['type']=='minecraft:crafting_shaped' and recipe['pattern']==pattern
        assert recipe['key']==({k:{'item':val} for k,val in keys.items()} if v=='1.21.1' else keys)
        assert recipe['result']=={'id':rid,'count':count}
        loot=load('data/ae2lpt/loot_table/blocks/'+path+'.json')
        assert [item['name'] for p in loot['pools'] for item in p['entries']]==[rid]
        assert rid in tags and load('assets/ae2lpt/blockstates/'+path+'.json')
        r[role]={'pattern':pattern,'keys':keys,'count':count,'drops_own_block':True,'minable_with_pickaxe':True}
    core_id='ae2lpt:loop_wireless_bridge_core'
    core_keys={'I':'minecraft:iron_ingot','F':'ae2lpt:loop_crystal_fragment','O':'ae2lpt:omnidirectional_connector'}
    core_shaped=load('data/ae2lpt/recipe/loop_wireless_bridge_core.json')
    assert core_shaped['type']=='minecraft:crafting_shaped' and core_shaped['pattern']==['IFI','FOF','IFI']
    assert core_shaped['key']==({k:{'item':val} for k,val in core_keys.items()} if v=='1.21.1' else core_keys)
    assert core_shaped['result']=={'id':core_id,'count':1}
    core_shapeless=load('data/ae2lpt/recipe/loop_wireless_bridge_core_shapeless.json')
    expected_ing=['ae2lpt:loop_integration_hub_placeholder','ae2lpt:omnidirectional_connector']
    assert core_shapeless['type']=='minecraft:crafting_shapeless'
    assert core_shapeless['ingredients']==([{'item':x} for x in expected_ing] if v=='1.21.1' else expected_ing)
    assert core_shapeless['result']=={'id':core_id,'count':1}
    core_loot=load('data/ae2lpt/loot_table/blocks/loop_wireless_bridge_core.json')
    assert [item['name'] for p in core_loot['pools'] for item in p['entries']]==[core_id]
    assert core_id in tags and load('assets/ae2lpt/blockstates/loop_wireless_bridge_core.json')
    cpu_c_tex=load('assets/ae2lpt/models/block/integration_hub/cpu_c.json')['textures']['chip']
    ph_tex=load('assets/ae2lpt/models/block/loop_integration_hub_placeholder.json')['textures']['chip']
    core_tex=load('assets/ae2lpt/models/block/loop_wireless_bridge_core.json')['textures']['chip']
    assert cpu_c_tex=='ae2lpt:block/integration_hub/placeholder_cpu_grid'
    assert ph_tex=='ae2lpt:block/integration_hub/placeholder_cpu_grid'
    assert core_tex=='ae2lpt:block/integration_hub/bridge_core_star'
    assert (g/'assets/ae2lpt/textures/block/integration_hub/placeholder_cpu_grid.png').is_file()
    assert (g/'assets/ae2lpt/textures/block/integration_hub/bridge_core_star.png').is_file()
    assert not (g/'assets/ae2lpt/textures/block/integration_hub/bridge_cross_black.png').exists()
    if v=='26.1.2':assert load('assets/ae2lpt/items/loop_wireless_bridge_core.json')['model']['model']=='ae2lpt:item/loop_wireless_bridge_core'
    r['wireless_bridge_core']={'shaped_pattern':['IFI','FOF','IFI'],'shapeless_ingredients':expected_ing,'drops_own_block':True,'minable_with_pickaxe':True}
    mixins=load('ae2lightoptimizer.mixins.json')['mixins']
    assert len(mixins)==len(set(mixins))
    return r
if __name__=='__main__':print(json.dumps({v:check(v) for v in ('1.21.1','26.1.2')},indent=2))
