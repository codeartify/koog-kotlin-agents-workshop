create table if not exists transformation_item (
    id text primary key, kind text not null, label text not null, chf integer check (chf >= 0),
    active boolean not null default true
);
create table if not exists transformation_guide (
    id text primary key, title text not null, instruction text not null, source text not null,
    active boolean not null default true
);
create table if not exists transformation_review (
    id bigint generated always as identity primary key, customer_id text not null references customers(id),
    recorded_at timestamptz not null default now(), snapshot jsonb not null
);
create index if not exists transformation_history on transformation_review(customer_id, id desc);

-- Illustrative equipment. Confirm the branch inventory before use.
insert into transformation_item(id,kind,label,chf) values
('hip','FLEXX','fle-xx Hip',null), ('chest','FLEXX','fle-xx Chest',null),
('calf','FLEXX','fle-xx Calf',null), ('back','FLEXX','fle-xx Back',null),
('leg','EGYM','EGYM Leg press',null), ('row','EGYM','EGYM Seated row',null),
('press','EGYM','EGYM Chest press',null), ('curl','EGYM','EGYM Leg curl',null),
('lat','EGYM','EGYM Lat pulldown',null), ('core','EGYM','EGYM Abdominal crunch',null),
('assessment','SERVICE','Transformation assessment',69),
('trial','PASS','4-week trial',150), ('quarter','PASS','3 months',399), ('year','PASS','12 months',999),
('single','CHECK','Individual review',null), ('four','CHECK','4 extra reviews',null),
('twelve','CHECK','12 extra reviews',null),
('private','RUN','Running school 1:1',600), ('pair','RUN','Running school 1:2',500),
('group','RUN','Running school 1:3 · 6 sessions',380)
on conflict do nothing;

-- Coaching guidance. Source links support principles, not local protocols or prices.
insert into transformation_guide(id,title,instruction,source) values
('strength','Strength and progression · ACSM 2026',
'Start with supervised technique and mobility for observed limitations. Train major muscle groups twice weekly when possible. Increase resistance gradually after controlled repetitions. Set local doses with the trainer.',
'https://acsm.org/resistance-training-guidelines-update-2026/'),
('protein','Protein · Morton et al. 2018',
'For healthy adults doing resistance training, discuss about 1.6 g protein per kg per day as a starting point. Adapt meal choices to current habits.',
'https://pubmed.ncbi.nlm.nih.gov/28698222/'),
('energy','Energy balance · ISSN position stand',
'Review the trend over several weeks. A sustained energy deficit is relevant to fat loss. Individualise the starting estimate and preserve training quality.',
'https://pubmed.ncbi.nlm.nih.gov/42867412/'),
('sleep','Sleep · AASM and SRS 2015',
'Discuss regular sleep and a consistent wind-down routine. Adults aged 18–60 should generally sleep at least seven hours regularly.',
'https://pmc.ncbi.nlm.nih.gov/articles/PMC4434546/'),
('gait','Movement and reviews · trainer protocol',
'Observe walking at a comfortable speed. Recheck walking, seca, EGYM Hub flexibility and the same strength stations together. Weight-only self checks do not include BIA. Do not diagnose gait disorders.',
'Internal coaching protocol')
on conflict do nothing;

-- Refresh the original default wording without replacing customised guidance.
update transformation_guide
set title = 'Movement and reviews · trainer protocol', source = 'Internal coaching protocol'
where id = 'gait' and title = 'Movement and reviews · workshop protocol'
and source = 'Internal coaching protocol · illustrative';

-- One row per preview. A conditional update records a single trainer attestation.
create table if not exists transformation_ai_permission (
    token uuid primary key,
    customer_id text not null references customers(id) on delete cascade,
    disclosure_hash bytea not null,
    notice_version text not null,
    expires_at timestamptz not null default now() + interval '10 minutes',
    attested_at timestamptz
);
create index if not exists pending_ai_expiry on transformation_ai_permission(expires_at) where attested_at is null;

-- Confirm stock and set local CHF prices before selling. Never reactivate retired items on restart.
insert into transformation_item(id,kind,label,chf) values
('prozis-creatine','SUPPLEMENT','Prozis Creatine MicronPure 300 g',null),
('prozis-whey','SUPPLEMENT','Prozis 100% Real Whey Protein 400 g',null)
on conflict do nothing;
