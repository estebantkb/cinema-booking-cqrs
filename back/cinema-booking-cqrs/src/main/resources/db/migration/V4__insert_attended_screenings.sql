set local time zone 'America/Guayaquil';

with attended_screening as (
    insert into screening (movie_id, auditorium_id, starts_at)
    select movie.id,
           1,
           (current_date - 1 + time '10:00' + (movie.id - 1) * interval '3 hours')::timestamptz
    from movie
    returning id, starts_at
),
attended_purchase as (
    insert into ticket_purchase (id, customer_id, screening_id, total, status, purchased_at)
    select gen_random_uuid(),
           customer.id,
           attended_screening.id,
           5.50,
           'CONFIRMED',
           attended_screening.starts_at - interval '1 day'
    from attended_screening
    cross join customer
    returning id, customer_id, screening_id
),
purchased_seat as (
    insert into ticket_purchase_seat (ticket_purchase_id, seat_code)
    select id, 'A' || customer_id
    from attended_purchase
)
insert into screening_sold_seat (screening_id, seat_code)
select screening_id, 'A' || customer_id
from attended_purchase;
