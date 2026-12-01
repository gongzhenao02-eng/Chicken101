// Existing room IDs keep messages and reactions shared with the original chat workspace.
window.DKUSpace = {
  projects: [
    {id:'atlas', name:'Campus Atlas', orbitDegrees:180, server:'campus', room:'campus-map', joined:true},
    {id:'rocket', name:'Rocket Builder', orbitDegrees:-55, server:'studio', room:'showcase', joined:true},
    {id:'sound', name:'Sound Archive', orbitDegrees:55}
  ],
  official: [
    {id:'announcements', name:'Announcements', server:'campus', room:'announcements'},
    {id:'general', name:'Campus commons', server:'campus', room:'general'},
    {id:'events', name:'Clubs & events', server:'campus', room:'events'}
  ],
  groups: [
    {id:'studio', name:'Game Studio', layer:'club', skin:'jade', server:'studio', room:'playtesting', joined:true},
    {id:'rally', name:'Rally Club', layer:'club', skin:'amber', server:'sports', room:'rally', joined:true},
    {id:'photo', name:'Photo Society', layer:'club', skin:'rose', joined:true},
    {id:'study', name:'Study Hall', layer:'club', skin:'ice', server:'study', room:'study-lounge'},
    {id:'film', name:'Film Club', layer:'club', skin:'slate'},
    {id:'table', name:'Table Seven', layer:'circle', skin:'violet', joined:true},
    {id:'night', name:'Night Walkers', layer:'circle', skin:'ice', joined:true},
    {id:'sketch', name:'Sketch Circle', layer:'circle', skin:'rose', joined:true},
    {id:'coffee', name:'Coffee Break', layer:'circle', skin:'amber'}
  ]
};
