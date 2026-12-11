-- Seed General Santos City barangays for Note location tagging
insert into public.barangays (name, city, province, lat, lng)
select * from (values
  ('Fatima', 'General Santos City', 'South Cotabato', 6.0638, 125.1264),
  ('Uhaw', 'General Santos City', 'South Cotabato', 6.0581, 125.1017),
  ('Calumpang', 'General Santos City', 'South Cotabato', 6.0864, 125.1469),
  ('Tambler', 'General Santos City', 'South Cotabato', 6.0319, 125.1481),
  ('Labangal', 'General Santos City', 'South Cotabato', 6.1033, 125.1583),
  ('Dadiangas South', 'General Santos City', 'South Cotabato', 6.1108, 125.1717),
  ('Lagao', 'General Santos City', 'South Cotabato', 6.1225, 125.1889),
  ('City Heights', 'General Santos City', 'South Cotabato', 6.1286, 125.1756)
) as v(name, city, province, lat, lng)
where not exists (select 1 from public.barangays limit 1);
