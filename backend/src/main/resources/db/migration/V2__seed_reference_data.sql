-- Categories and cost centers. In a real system these would be synced from an ERP or master-data service.
insert into category (id, name)
values (1, 'IT Equipment'),
       (2, 'Software'),
       (3, 'Facilities'),
       (4, 'Vehicles & Fleet');

insert into cost_center (id, code, name, category_id)
values (101, 'IT-100', 'Workplace IT', 1),
       (102, 'IT-200', 'Data Center', 1),
       (201, 'SW-100', 'Licenses', 2),
       (202, 'SW-200', 'Cloud Services', 2),
       (301, 'FC-100', 'Office Maintenance', 3),
       (302, 'FC-200', 'Warehouse Equipment', 3),
       (401, 'VF-100', 'Truck Fleet', 4),
       (402, 'VF-200', 'Company Cars', 4);
